package network;

import model.PeerInfo;
import java.io.IOException;
import java.net.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class MulticastDiscovery {
    private static final String MULTICAST_ADDRESS = "230.0.0.1";
    private static final int MULTICAST_PORT = 8888;
    private static final int HEARTBEAT_INTERVAL = 3000;
    private static final int PEER_TIMEOUT = 15000;

    private MulticastSocket multicastSocket;
    private InetAddress group;
    private String myNickname;
    private int myTcpPort;
    private String myIp;

    private Map<String, PeerInfo> discoveredPeers = new ConcurrentHashMap<>();
    private volatile boolean running = true;

    private Consumer<List<PeerInfo>> onPeerListUpdate;

    public MulticastDiscovery(String nickname, int tcpPort) throws UnknownHostException, SocketException {
        this.myNickname = nickname;
        this.myTcpPort = tcpPort;
        this.myIp = InetAddress.getLocalHost().getHostAddress();
        this.group = InetAddress.getByName(MULTICAST_ADDRESS);
    }

    public void setOnPeerListUpdate(Consumer<List<PeerInfo>> callback) {
        this.onPeerListUpdate = callback;
    }

    public void start() throws IOException {
        multicastSocket = new MulticastSocket(MULTICAST_PORT);
        multicastSocket.setReuseAddress(true);

        try {
            multicastSocket.joinGroup(group);
        } catch (Exception e) {
            System.out.println("Multicast не работает, используйте ручной вызов");
        }

        new Thread(this::sendHeartbeats).start();
        new Thread(this::receiveHeartbeats).start();
        new Thread(this::checkHeartbeats).start();
    }

    private void sendHeartbeats() {
        while (running) {
            try {
                String message = String.format("HELLO\t%s\t%s\t%d", myNickname, myIp, myTcpPort);
                byte[] buffer = message.getBytes();
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length, group, MULTICAST_PORT);
                multicastSocket.send(packet);
                Thread.sleep(HEARTBEAT_INTERVAL);
            } catch (InterruptedException e) {
                break;
            } catch (IOException e) {
            }
        }
    }

    private void receiveHeartbeats() {
        byte[] buffer = new byte[1024];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

        while (running) {
            try {
                multicastSocket.receive(packet);
                String message = new String(packet.getData(), 0, packet.getLength());

                if (message.startsWith("HELLO")) {
                    String[] parts = message.split("\t");
                    if (parts.length == 4) {
                        String peerName = parts[1];
                        String peerIp = parts[2];
                        int peerTcpPort = Integer.parseInt(parts[3]);

                        if (!peerName.equals(myNickname)) {
                            PeerInfo peer = discoveredPeers.get(peerName);
                            if (peer == null) {
                                peer = new PeerInfo(peerName, peerIp, peerTcpPort);
                                discoveredPeers.put(peerName, peer);
                                notifyUpdate();
                            } else {
                                peer.updateLastSeen();
                            }
                        }
                    }
                }
            } catch (SocketException e) {
                break;
            } catch (IOException e) {
                // ignore
            }
        }
    }

    private void checkHeartbeats() {
        while (running) {
            try {
                Thread.sleep(5000);
                boolean changed = false;
                Iterator<Map.Entry<String, PeerInfo>> it = discoveredPeers.entrySet().iterator();
                while (it.hasNext()) {
                    if (!it.next().getValue().isOnline()) {
                        it.remove();
                        changed = true;
                    }
                }
                if (changed) notifyUpdate();
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    private void notifyUpdate() {
        if (onPeerListUpdate != null) {
            onPeerListUpdate.accept(new ArrayList<>(discoveredPeers.values()));
        }
    }

    public List<PeerInfo> getDiscoveredPeers() {
        return new ArrayList<>(discoveredPeers.values());
    }

    public void stop() {
        running = false;
        if (multicastSocket != null && !multicastSocket.isClosed()) {
            try {
                multicastSocket.leaveGroup(group);
                multicastSocket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}