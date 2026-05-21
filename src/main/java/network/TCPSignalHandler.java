package network;

import model.PeerInfo;
import java.io.*;
import java.net.*;
import java.util.function.Consumer;

public class TCPSignalHandler {
    private ServerSocket serverSocket;
    private Socket activeSocket;
    private PrintWriter out;
    private BufferedReader in;

    private int localPort;
    private String myNickname;

    private Consumer<PeerInfo> onIncomingCall;
    private Runnable onCallAccepted;
    private Runnable onCallEnded;
    private Consumer<String> onTextMessage;
    private Consumer<String> onStatus;

    public TCPSignalHandler(String nickname, int port) {
        this.myNickname = nickname;
        this.localPort = port;
    }

    public void setOnIncomingCall(Consumer<PeerInfo> callback) { this.onIncomingCall = callback; }
    public void setOnCallAccepted(Runnable callback) { this.onCallAccepted = callback; }
    public void setOnCallEnded(Runnable callback) { this.onCallEnded = callback; }
    public void setOnTextMessage(Consumer<String> callback) { this.onTextMessage = callback; }
    public void setOnStatus(Consumer<String> callback) { this.onStatus = callback; }

    public void startListening() throws IOException {
        serverSocket = new ServerSocket(localPort);

        new Thread(() -> {
            try {
                while (!serverSocket.isClosed()) {
                    Socket socket = serverSocket.accept();
                    // Сохраняем сокет для активного звонка
                    this.activeSocket = socket;
                    this.out = new PrintWriter(socket.getOutputStream(), true);
                    this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                    handleIncomingConnection(socket);
                }
            } catch (IOException e) {
                if (!serverSocket.isClosed()) e.printStackTrace();
            }
        }).start();

        updateStatus("Ожидание звонков на порту " + localPort);
    }

    private void handleIncomingConnection(Socket socket) {
        try {
            String line = in.readLine();

            if (line != null && line.startsWith("CALL_START")) {
                String[] parts = line.split(" ");
                if (parts.length >= 3) {
                    String callerName = parts[1];
                    int callerUdpPort = Integer.parseInt(parts[2]);
                    String callerIp = socket.getInetAddress().getHostAddress();

                    PeerInfo caller = new PeerInfo(callerName, callerIp, socket.getPort());
                    caller.setUdpPort(callerUdpPort);

                    updateStatus("Входящий звонок от " + callerName);

                    if (onIncomingCall != null) {
                        onIncomingCall.accept(caller);
                    }

                    new Thread(this::listenForCommands).start();
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void initiateCall(String remoteIp, int remoteTcpPort, int myUdpPort) throws IOException {
        activeSocket = new Socket(remoteIp, remoteTcpPort);
        out = new PrintWriter(activeSocket.getOutputStream(), true);
        in = new BufferedReader(new InputStreamReader(activeSocket.getInputStream()));

        out.println("CALL_START " + myNickname + " " + myUdpPort);
        updateStatus("CALL_START отправлен на " + remoteIp + ":" + remoteTcpPort);

        new Thread(this::listenForCommands).start();
    }

    public void acceptCall(PeerInfo caller, int myUdpPort) throws IOException {
        if (out != null) {
            out.println("CALL_ACCEPTED " + myNickname + " " + myUdpPort);
            updateStatus("CALL_ACCEPTED отправлен");
        } else {
            throw new IOException("Нет активного соединения для принятия звонка");
        }
    }

    private void listenForCommands() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.startsWith("CALL_ACCEPTED")) {
                    updateStatus("CALL_ACCEPTED получен");
                    if (onCallAccepted != null) onCallAccepted.run();

                } else if (line.startsWith("CALL_END")) {
                    updateStatus("CALL_END получен");
                    if (onCallEnded != null) onCallEnded.run();
                    break;

                } else if (line.startsWith("MESSAGE")) {
                    String msg = line.substring(8);
                    if (onTextMessage != null) onTextMessage.accept(msg);
                }
            }
        } catch (IOException e) {
            if (activeSocket != null && !activeSocket.isClosed()) {
                updateStatus("Соединение потеряно");
                if (onCallEnded != null) onCallEnded.run();
            }
        }
    }

    public void sendCallEnd() {
        if (out != null) {
            out.println("CALL_END");
        }
        closeConnection();
    }

    public void sendTextMessage(String message) {
        if (out != null) {
            out.println("MESSAGE " + message);
        }
    }

    public void closeConnection() {
        try {
            if (out != null) out.close();
            if (in != null) in.close();
            if (activeSocket != null && !activeSocket.isClosed()) {
                activeSocket.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void stopListening() {
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void updateStatus(String status) {
        if (onStatus != null) onStatus.accept(status);
    }
}