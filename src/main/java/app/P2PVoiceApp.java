package app;

import model.PeerInfo;
import network.*;
import ui.P2PVoiceGUI;

import java.util.*;

public class P2PVoiceApp {
    private String myNickname;
    private int myTcpPort;
    private int myUdpPort;

    private TCPSignalHandler tcpHandler;
    private UDPAudioStream audioStream;
    private MulticastDiscovery discovery;

    private P2PVoiceGUI gui;
    private PeerInfo currentCallPeer;
    private boolean inCall = false;
    private PeerInfo pendingCall = null;

    public P2PVoiceApp(String nickname, int tcpPort, int udpPort, P2PVoiceGUI gui) {
        this.myNickname = nickname;
        this.myTcpPort = tcpPort;
        this.myUdpPort = udpPort;
        this.gui = gui;
    }

    public void start() throws Exception {
        tcpHandler = new TCPSignalHandler(myNickname, myTcpPort);
        tcpHandler.setOnIncomingCall(this::onIncomingCall);
        tcpHandler.setOnCallAccepted(this::handleCallAccepted);
        tcpHandler.setOnCallEnded(this::handleCallEnded);
        tcpHandler.setOnTextMessage(this::handleTextMessage);
        tcpHandler.setOnStatus(gui::updateStatus);
        tcpHandler.startListening();

        audioStream = new UDPAudioStream(myUdpPort);

        discovery = new MulticastDiscovery(myNickname, myTcpPort);
        discovery.setOnPeerListUpdate(peers -> gui.updatePeerList(peers));
        discovery.start();

        gui.updateStatus("Приложение запущено");
    }

    private void onIncomingCall(PeerInfo caller) {
        pendingCall = caller;
        boolean accepted = gui.showIncomingCallDialog(caller.getName());
        if (accepted) {
            acceptPendingCall();
        } else {
            pendingCall = null;
        }
    }

    private void acceptPendingCall() {
        if (pendingCall == null) return;

        try {
            currentCallPeer = pendingCall;
            gui.updateStatus("Принимаем звонок от " + currentCallPeer.getName());

            tcpHandler.acceptCall(currentCallPeer, myUdpPort);

            audioStream.startStream(currentCallPeer.getIp(), currentCallPeer.getUdpPort());
            inCall = true;
            gui.onCallStarted();
            gui.updateStatus("Разговор с " + currentCallPeer.getName());
            pendingCall = null;
        } catch (Exception e) {
            gui.updateStatus("Ошибка принятия звонка: " + e.getMessage());
            e.printStackTrace();
            pendingCall = null;
        }
    }

    private void handleCallAccepted() {
        if (currentCallPeer != null && !inCall) {
            audioStream.startStream(currentCallPeer.getIp(), currentCallPeer.getUdpPort());
            inCall = true;
            gui.onCallStarted();
            gui.updateStatus("Разговор начался с " + currentCallPeer.getName());
        }
    }

    private void handleCallEnded() {
        stopCall();
    }

    private void handleTextMessage(String message) {
        gui.showMessage(message);
    }

    public void initiateCall(PeerInfo peer) {
        if (inCall) {
            gui.updateStatus("Уже в разговоре");
            return;
        }
        try {
            currentCallPeer = peer;
            tcpHandler.initiateCall(peer.getIp(), peer.getTcpPort(), myUdpPort);
        } catch (Exception e) {
            gui.updateStatus("Ошибка вызова: " + e.getMessage());
        }
    }

    public void initiateCallManual(String ip, int port) {
        if (inCall) {
            gui.updateStatus("Уже в разговоре");
            return;
        }
        try {
            PeerInfo tempPeer = new PeerInfo("Собеседник", ip, port);
            tempPeer.setUdpPort(port + 1);
            currentCallPeer = tempPeer;
            tcpHandler.initiateCall(ip, port, myUdpPort);
        } catch (Exception e) {
            gui.updateStatus("Ошибка: " + e.getMessage());
        }
    }

    public void stopCall() {
        if (inCall) {
            tcpHandler.sendCallEnd();
            audioStream.stopStream();
            tcpHandler.closeConnection();
            inCall = false;
            currentCallPeer = null;
            gui.onCallEnded();
        }
    }

    public void sendTextMessage(String message) {
        if (inCall) {
            tcpHandler.sendTextMessage(message);
            gui.updateStatus("Я: " + message);
        } else {
            gui.updateStatus("Нет активного звонка");
        }
    }

    public List<PeerInfo> getDiscoveredPeers() {
        return discovery.getDiscoveredPeers();
    }

    public void shutdown() {
        stopCall();
        if (tcpHandler != null) tcpHandler.stopListening();
        if (audioStream != null) audioStream.close();
        if (discovery != null) discovery.stop();
    }
}