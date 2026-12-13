package fr.baytii.app;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.zerotier.sockets.ZeroTierNative;
import com.zerotier.sockets.ZeroTierNode;
import com.zerotier.sockets.ZeroTierSocket;

import java.io.Closeable;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * ZeroTier intégré à l'appli (libzt) : le téléphone rejoint le réseau ZeroTier sans VPN système.
 * Un relais local (127.0.0.1, port libre) transmet les connexions de l'interface vers
 * Home Assistant à travers ZeroTier. Rien n'est écrit en dur : réseau et adresse viennent des Réglages.
 */
@CapacitorPlugin(name = "BaytiiZeroTier")
public class ZeroTierPlugin extends Plugin {
    private static final Object VERROU = new Object();
    private static ZeroTierNode noeud;
    private static long reseau;
    private static volatile String etat = "arret";
    private static volatile String erreur = "";
    private static volatile String hote = "";
    private static volatile int port = 8123;
    private static ServerSocket relais;
    private static volatile boolean attente;

    @PluginMethod
    public void start(PluginCall call) {
        String net = call.getString("network", "");
        String h = call.getString("host", "");
        Integer p = call.getInt("port", 8123);
        // Sans réseau : démarre seulement le nœud (pour afficher son identifiant à autoriser).
        if (net == null || net.isEmpty()) net = "";
        else if (!net.matches("[0-9a-fA-F]{16}")) { call.reject("reseau"); return; }
        if (h != null && !h.isEmpty()) hote = h;
        port = p == null ? 8123 : p;
        final long id = net.isEmpty() ? 0 : new BigInteger(net, 16).longValue();
        final File dossier = new File(getContext().getFilesDir(), "zerotier");
        synchronized (VERROU) {
            if (noeud == null && !"demarrage".equals(etat)) {
                etat = "demarrage"; erreur = "";
                new Thread(() -> demarrer(dossier, id), "zt-demarrage").start();
            } else if (noeud != null && id != 0 && id != reseau && !"demarrage".equals(etat)) {
                attente = false;
                final long ancien = reseau;
                new Thread(() -> rejoindre(ancien, id), "zt-reseau").start();
            }
        }
        call.resolve(statut());
    }

    @PluginMethod
    public void status(PluginCall call) { call.resolve(statut()); }

    private static JSObject statut() {
        JSObject r = new JSObject();
        r.put("etat", etat);
        r.put("erreur", erreur);
        try {
            if (noeud != null) {
                r.put("noeud", String.format("%010x", noeud.getId()));
                if (reseau != 0 && noeud.isNetworkTransportReady(reseau)) {
                    InetAddress ip = noeud.getIPv4Address(reseau);
                    if (ip != null) r.put("ip", ip.getHostAddress());
                }
            }
        } catch (Throwable t) { /* nœud en cours de démarrage */ }
        if (relais != null && !relais.isClosed()) r.put("port", relais.getLocalPort());
        return r;
    }

    private void demarrer(File dossier, long id) {
        try {
            dossier.mkdirs();
            ZeroTierNode n = new ZeroTierNode();
            n.initFromStorage(dossier.getAbsolutePath());
            n.initSetEventHandler((x, code) -> {
                if (code == ZeroTierNative.ZTS_EVENT_NETWORK_ACCESS_DENIED) etat = "refuse";
                else if (code == ZeroTierNative.ZTS_EVENT_NETWORK_NOT_FOUND) etat = "introuvable";
                else if (code == ZeroTierNative.ZTS_EVENT_NODE_OFFLINE) etat = "hors_ligne";
            });
            n.start();
            synchronized (VERROU) { noeud = n; }
            while (!n.isOnline()) Thread.sleep(100);
            etat = "en_ligne";
            if (id != 0) rejoindre(0, id);
            else attente = true;
        } catch (Throwable t) {
            etat = "erreur"; erreur = String.valueOf(t);
        }
    }

    private void rejoindre(long ancien, long id) {
        try {
            if (ancien != 0) noeud.leave(ancien);
            reseau = id;
            etat = "connexion";
            noeud.join(id);
            // Attend l'autorisation du membre (my.zerotier.com) puis l'adresse IP.
            while (!noeud.isNetworkTransportReady(id) || noeud.getIPv4Address(id) == null) {
                if (reseau != id) return;
                Thread.sleep(200);
            }
            ouvrirRelais();
            etat = "pret";
        } catch (Throwable t) {
            etat = "erreur"; erreur = String.valueOf(t);
        }
    }

    private static synchronized void ouvrirRelais() throws Exception {
        if (relais != null && !relais.isClosed()) return;
        relais = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
        final ServerSocket s = relais;
        new Thread(() -> {
            while (!s.isClosed()) {
                try {
                    Socket c = s.accept();
                    new Thread(() -> relayer(c), "zt-relais").start();
                } catch (Exception e) { /* socket fermé */ }
            }
        }, "zt-ecoute").start();
    }

    private static void relayer(Socket local) {
        ZeroTierSocket distant = null;
        try {
            local.setTcpNoDelay(true);
            distant = new ZeroTierSocket(hote, port);
            final ZeroTierSocket d = distant;
            Thread montee = copier(local.getInputStream(), d.getOutputStream(), local, d);
            copier(d.getInputStream(), local.getOutputStream(), local, d).join();
            montee.join();
        } catch (Exception e) {
            fermer(local);
            if (distant != null) try { distant.close(); } catch (Exception x) { }
        }
    }

    private static Thread copier(InputStream in, OutputStream out, Socket local, ZeroTierSocket distant) {
        Thread t = new Thread(() -> {
            byte[] b = new byte[16384];
            try {
                int n;
                while ((n = in.read(b)) > 0) { out.write(b, 0, n); out.flush(); }
            } catch (Exception e) { /* fin de connexion */ }
            fermer(local);
            try { distant.close(); } catch (Exception x) { }
        }, "zt-copie");
        t.start();
        return t;
    }

    private static void fermer(Closeable c) { try { c.close(); } catch (Exception e) { } }
}
