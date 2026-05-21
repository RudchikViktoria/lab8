package model;

public class PeerInfo {
    private String name;
    private String ip;
    private int tcpPort;
    private int udpPort;
    private long lastSeen;

    public PeerInfo(String name, String ip, int tcpPort) {
        this.name = name;
        this.ip = ip;
        this.tcpPort = tcpPort;
        this.lastSeen = System.currentTimeMillis();
    }

    public String getName() { return name; }
    public String getIp() { return ip; }
    public int getTcpPort() { return tcpPort; }
    public int getUdpPort() { return udpPort; }
    public void setUdpPort(int udpPort) { this.udpPort = udpPort; }
    public long getLastSeen() { return lastSeen; }
    public void updateLastSeen() { this.lastSeen = System.currentTimeMillis(); }

    public boolean isOnline() {
        return (System.currentTimeMillis() - lastSeen) < 15000;
    }

    @Override
    public String toString() {
        return name + " (" + ip + ":" + tcpPort + ")";
    }
}