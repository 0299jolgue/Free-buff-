package com.supercell.brawlstars.v70;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.util.ArrayList;
import java.util.List;

/** Cliente ADB minimo (sem ficheiros extra) para emuladores. */
public class Adb {
    static final int A_CNXN = 0x4e584e43;
    static final int A_AUTH = 0x48545541;
    static final int A_OPEN = 0x4e45504f;
    static final int A_OKAY = 0x59414b4f;
    static final int A_CLSE = 0x45534c43;
    static final int A_WRTE = 0x45545257;

    static void writeInt(ByteArrayOutputStream b, int v) {
        b.write(v & 0xff); b.write((v >> 8) & 0xff); b.write((v >> 16) & 0xff); b.write((v >> 24) & 0xff);
    }

    static void send(OutputStream os, int cmd, int a0, int a1, byte[] data) throws Exception {
        int n = data == null ? 0 : data.length;
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        writeInt(b, cmd); writeInt(b, a0); writeInt(b, a1); writeInt(b, n); writeInt(b, 0);
        writeInt(b, cmd ^ 0xffffffff);
        if (n > 0) b.write(data);
        os.write(b.toByteArray());
        os.flush();
    }

    static int readInt(InputStream in) throws Exception {
        int a = in.read(), b = in.read(), c = in.read(), d = in.read();
        if (a < 0 || b < 0 || c < 0 || d < 0) throw new EOFException();
        return a | (b << 8) | (c << 16) | (d << 24);
    }

    static byte[] readN(InputStream in, int n) throws Exception {
        byte[] b = new byte[n];
        int o = 0;
        while (o < n) {
            int r = in.read(b, o, n - o);
            if (r < 0) throw new EOFException();
            o += r;
        }
        return b;
    }

    static KeyPair key(Context ctx) {
        File f = new File(ctx.getFilesDir(), "adbkey");
        if (f.exists()) {
            try {
                ObjectInputStream oi = new ObjectInputStream(new FileInputStream(f));
                KeyPair kp = (KeyPair) oi.readObject();
                oi.close();
                if (kp != null) return kp;
            } catch (Exception e) {}
        }
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            KeyPair kp = g.generateKeyPair();
            ObjectOutputStream oo = new ObjectOutputStream(new FileOutputStream(f));
            oo.writeObject(kp);
            oo.close();
            return kp;
        } catch (Exception e) {
            return null;
        }
    }

    static void writeWords(ByteArrayOutputStream b, BigInteger v, int words) {
        BigInteger mask = BigInteger.valueOf(0xffffffffL);
        BigInteger cur = v;
        for (int i = 0; i < words; i++) {
            writeInt(b, cur.and(mask).intValue());
            cur = cur.shiftRight(32);
        }
    }

    static byte[] pubKey(KeyPair kp) throws Exception {
        RSAPublicKey pub = (RSAPublicKey) kp.getPublic();
        BigInteger n = pub.getModulus();
        int words = (n.bitLength() + 31) / 32;
        BigInteger r32 = BigInteger.ONE.shiftLeft(32);
        BigInteger n0 = n.mod(r32);
        BigInteger n0inv = r32.subtract(n0.modInverse(r32)).mod(r32);
        BigInteger rr = BigInteger.ONE.shiftLeft(2 * 32 * words).mod(n);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        writeInt(b, words);
        writeWords(b, n, words);
        writeWords(b, rr, words);
        writeInt(b, n0inv.intValue());
        String s = android.util.Base64.encodeToString(b.toByteArray(), android.util.Base64.NO_WRAP) + " user@android";
        byte[] sb = s.getBytes("UTF-8");
        byte[] out = new byte[sb.length + 1];
        System.arraycopy(sb, 0, out, 0, sb.length);
        out[sb.length] = 0;
        return out;
    }

    static byte[] sign(KeyPair kp, byte[] token) throws Exception {
        Signature sg = Signature.getInstance("SHA1withRSA");
        sg.initSign(kp.getPrivate());
        sg.update(token);
        return sg.sign();
    }

    /** Corre um comando shell via ADB. Devolve null se nao conseguiu ligar. */
    public static String shell(Context ctx, String host, int port, String cmd) {
        Socket s = null;
        try {
            s = new Socket();
            s.connect(new InetSocketAddress(host, port), 600);
            s.setSoTimeout(3000);
            InputStream in = s.getInputStream();
            OutputStream os = s.getOutputStream();
            send(os, A_CNXN, 0x01000000, 4096, "host::\0".getBytes("UTF-8"));
            boolean ready = false;
            int authTries = 0;
            for (int i = 0; i < 8; i++) {
                int id = readInt(in), a0 = readInt(in), a1 = readInt(in), len = readInt(in);
                readInt(in); readInt(in);
                byte[] data = len > 0 ? readN(in, len) : new byte[0];
                if (id == A_CNXN) { ready = true; break; }
                if (id == A_AUTH) {
                    KeyPair kp = key(ctx);
                    if (kp == null) break;
                    if (authTries == 0) send(os, A_AUTH, 2, 0, sign(kp, data));
                    else send(os, A_AUTH, 3, 0, pubKey(kp));
                    authTries++;
                }
            }
            if (!ready) return null;
            send(os, A_OPEN, 1, 0, ("shell:" + cmd + "\0").getBytes("UTF-8"));
            int remote = 0;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 400; i++) {
                int id = readInt(in), a0 = readInt(in), a1 = readInt(in), len = readInt(in);
                readInt(in); readInt(in);
                byte[] data = len > 0 ? readN(in, len) : new byte[0];
                if (id == A_OKAY) {
                    if (remote == 0) { remote = a0; send(os, A_OKAY, 1, remote, new byte[0]); }
                } else if (id == A_WRTE) {
                    if (remote == 0) remote = a0;
                    sb.append(new String(data, "UTF-8"));
                    send(os, A_OKAY, 1, remote, new byte[0]);
                } else if (id == A_CLSE) {
                    break;
                }
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            try { if (s != null) s.close(); } catch (Exception e) {}
        }
    }
}
