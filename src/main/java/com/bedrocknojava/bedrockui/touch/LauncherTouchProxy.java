package com.bedrocknojava.bedrockui.touch;

import com.mojang.logging.LogUtils;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet6Address;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.linux.DynamicLinkLoader;
import org.slf4j.Logger;

/**
 * Recebe o multitoque de verdade dos launchers de celular que falam o protocolo do mod
 * TouchController (Zalith Launcher 2, Fold Craft Launcher, Amethyst…).
 *
 * <p>O launcher abre um socket Unix (namespace abstrato do Android) e passa o nome em
 * {@code TOUCH_CONTROLLER_PROXY_SOCKET}; o jogo conecta nele. Versões antigas usam UDP em
 * {@code TOUCH_CONTROLLER_PROXY} (porta). Cada mensagem: [tamanho: 1 byte] [tipo: int] [dados],
 * em big-endian. Coordenadas vêm de 0 a 1.
 *
 * <p>Java não abre socket no namespace abstrato, então a conexão é feita chamando a libc
 * diretamente pelo LWJGL (que já vem com o Minecraft).
 */
public final class LauncherTouchProxy {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int MSG_ADD_POINTER = 1;
    private static final int MSG_REMOVE_POINTER = 2;
    private static final int MSG_CLEAR_POINTER = 3;
    private static final int MSG_INITIALIZE = 10;

    /** Evento de toque já decodificado (x/y de 0 a 1). */
    public record Event(int type, int index, float x, float y) {
        public static final int MOVE = 0;
        public static final int UP = 1;
        public static final int CLEAR = 2;
    }

    private static final Queue<Event> EVENTS = new ConcurrentLinkedQueue<>();
    private static volatile boolean connected;

    private LauncherTouchProxy() {}

    /** O launcher está mandando toques por aqui (multitoque disponível). */
    public static boolean isConnected() {
        return connected;
    }

    public static Event poll() {
        return EVENTS.poll();
    }

    public static void start() {
        String socketName = System.getenv("TOUCH_CONTROLLER_PROXY_SOCKET");
        String udpPort = System.getenv("TOUCH_CONTROLLER_PROXY");
        Thread thread;
        if (socketName != null && !socketName.isEmpty()) {
            thread = new Thread(() -> runUnix(socketName), "BedrockUI touch proxy");
        } else if (udpPort != null && !udpPort.isEmpty()) {
            thread = new Thread(() -> runUdp(udpPort), "BedrockUI touch proxy (UDP)");
        } else {
            LOGGER.info("Bedrock UI: launcher sem multitoque (TouchController); usando um dedo por vez");
            return;
        }
        thread.setDaemon(true);
        thread.start();
    }

    // ------------------------------------------------------------------ decodificação

    private static void handle(ByteBuffer msg) {
        if (msg.remaining() < 4) {
            return;
        }
        int type = msg.getInt();
        switch (type) {
            case MSG_ADD_POINTER -> {
                if (msg.remaining() == 12) {
                    connected = true;
                    EVENTS.add(new Event(Event.MOVE, msg.getInt(), msg.getFloat(), msg.getFloat()));
                }
            }
            case MSG_REMOVE_POINTER -> {
                if (msg.remaining() == 4) {
                    EVENTS.add(new Event(Event.UP, msg.getInt(), 0, 0));
                }
            }
            case MSG_CLEAR_POINTER -> EVENTS.add(new Event(Event.CLEAR, -1, 0, 0));
            default -> {
                // Vibração, teclado, capacidades… não usamos.
            }
        }
    }

    // ------------------------------------------------------------------ UDP (legado)

    private static void runUdp(String portText) {
        try {
            int port = Integer.parseInt(portText.trim());
            Inet6Address localhost = (Inet6Address) Inet6Address.getByAddress("localhost",
                    new byte[] {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1});
            try (DatagramSocket socket = new DatagramSocket(new InetSocketAddress(localhost, port))) {
                LOGGER.info("Bedrock UI: multitoque via UDP na porta {}", port);
                byte[] data = new byte[1024];
                DatagramPacket packet = new DatagramPacket(data, data.length);
                while (true) {
                    socket.receive(packet);
                    handle(ByteBuffer.wrap(data, 0, packet.getLength()));
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Bedrock UI: multitoque UDP falhou", e);
        }
    }

    // ------------------------------------------------------------------ socket Unix

    private static final int AF_UNIX = 1;
    private static final int SOCK_STREAM = 1;

    private static void runUnix(String name) {
        long libc = 0;
        for (String lib : new String[] {"libc.so", "libc.so.6"}) {
            libc = DynamicLinkLoader.dlopen(lib, DynamicLinkLoader.RTLD_NOW);
            if (libc != 0) {
                break;
            }
        }
        long fnSocket = libc == 0 ? 0 : DynamicLinkLoader.dlsym(libc, "socket");
        long fnConnect = libc == 0 ? 0 : DynamicLinkLoader.dlsym(libc, "connect");
        long fnRead = libc == 0 ? 0 : DynamicLinkLoader.dlsym(libc, "read");
        long fnWrite = libc == 0 ? 0 : DynamicLinkLoader.dlsym(libc, "write");
        long fnClose = libc == 0 ? 0 : DynamicLinkLoader.dlsym(libc, "close");
        if (fnSocket == 0 || fnConnect == 0 || fnRead == 0 || fnWrite == 0 || fnClose == 0) {
            LOGGER.warn("Bedrock UI: libc não encontrada, sem multitoque");
            return;
        }

        byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
        // sockaddr_un: sa_family (2 bytes) + sun_path (108). Namespace abstrato: sun_path[0] = 0.
        ByteBuffer addr = MemoryUtil.memCalloc(2 + 108);
        ByteBuffer buf = MemoryUtil.memAlloc(256).order(java.nio.ByteOrder.BIG_ENDIAN);
        try {
            addr.order(java.nio.ByteOrder.nativeOrder()).putShort(0, (short) AF_UNIX);
            for (int i = 0; i < nameBytes.length && i < 106; i++) {
                addr.put(3 + i, nameBytes[i]);
            }
            long addrLen = 3 + Math.min(nameBytes.length, 106);

            while (true) {
                int fd = JNI.invokeI(AF_UNIX, SOCK_STREAM, 0, fnSocket);
                if (fd < 0) {
                    LOGGER.warn("Bedrock UI: socket() falhou");
                    return;
                }
                int rc = (int) JNI.invokePPP(fd, MemoryUtil.memAddress(addr), addrLen, fnConnect);
                if (rc != 0) {
                    JNI.invokeI(fd, fnClose);
                    sleep(1000);
                    continue;
                }
                LOGGER.info("Bedrock UI: conectado ao launcher para multitoque");

                // Avisa o launcher que o jogo está pronto (InitializeMessage).
                buf.clear();
                buf.put(0, (byte) 4).putInt(1, MSG_INITIALIZE);
                JNI.invokePPP(fd, MemoryUtil.memAddress(buf), 5L, fnWrite);

                try {
                    while (true) {
                        if (!readFully(fd, buf, 0, 1, fnRead)) {
                            break;
                        }
                        int len = buf.get(0) & 0xFF;
                        if (len == 0 || !readFully(fd, buf, 0, len, fnRead)) {
                            break;
                        }
                        byte[] msg = new byte[len];
                        buf.get(0, msg);
                        handle(ByteBuffer.wrap(msg));
                    }
                } finally {
                    JNI.invokeI(fd, fnClose);
                    connected = false;
                    EVENTS.add(new Event(Event.CLEAR, -1, 0, 0));
                }
                LOGGER.info("Bedrock UI: launcher desconectou; tentando de novo");
                sleep(1000);
            }
        } catch (Throwable t) {
            LOGGER.warn("Bedrock UI: multitoque falhou", t);
        } finally {
            MemoryUtil.memFree(addr);
            MemoryUtil.memFree(buf);
        }
    }

    private static boolean readFully(int fd, ByteBuffer buf, int off, int len, long fnRead) {
        int got = 0;
        while (got < len) {
            long n = JNI.invokePPP(fd, MemoryUtil.memAddress(buf) + off + got, (long) (len - got), fnRead);
            if (n <= 0) {
                return false;
            }
            got += (int) n;
        }
        return true;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

}
