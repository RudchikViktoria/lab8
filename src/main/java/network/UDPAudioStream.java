package network;

import javax.sound.sampled.*;
import java.io.IOException;
import java.net.*;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.Queue;

public class UDPAudioStream {
    private static final float SAMPLE_RATE = 16000;  // качество гц
    private static final int SAMPLE_SIZE_BITS = 16;
    private static final int CHANNELS = 1;
    private static final int BUFFER_SIZE = 512;

    private Queue<byte[]> jitterBuffer = new LinkedList<>();
    private static final int JITTER_SIZE = 3;

    private DatagramSocket udpSocket;
    private TargetDataLine microphone;
    private SourceDataLine speaker;

    private Thread sendThread;
    private Thread receiveThread;
    private volatile boolean isRunning = false;

    private String remoteIp;
    private int remotePort;

    public UDPAudioStream(int localPort) throws LineUnavailableException, SocketException {
        initAudioDevices();
        udpSocket = new DatagramSocket(localPort);
        udpSocket.setSoTimeout(50);
        System.out.println("[UDP] Сокет создан на порту " + localPort);
    }

    private void initAudioDevices() throws LineUnavailableException {
        AudioFormat format = getAudioFormat();

        DataLine.Info targetInfo = new DataLine.Info(TargetDataLine.class, format);
        microphone = (TargetDataLine) AudioSystem.getLine(targetInfo);
        microphone.open(format);
        System.out.println("[UDP] Микрофон инициализирован");

        DataLine.Info sourceInfo = new DataLine.Info(SourceDataLine.class, format);
        speaker = (SourceDataLine) AudioSystem.getLine(sourceInfo);
        speaker.open(format);
        speaker.start();
        System.out.println("[UDP] Динамики инициализированы");
    }

    private AudioFormat getAudioFormat() {
        return new AudioFormat(SAMPLE_RATE, SAMPLE_SIZE_BITS, CHANNELS, true, false);
    }

    public void startStream(String remoteIp, int remotePort) {
        this.remoteIp = remoteIp;
        this.remotePort = remotePort;
        isRunning = true;

        System.out.println("[UDP] Запуск аудиопотока на " + remoteIp + ":" + remotePort);

        sendThread = new Thread(this::sendAudio);
        receiveThread = new Thread(this::receiveAudio);

        sendThread.start();
        receiveThread.start();
        microphone.start();

        new Thread(this::playFromJitterBuffer).start();
    }

    private void sendAudio() {
        byte[] buffer = new byte[BUFFER_SIZE];

        try {
            InetAddress address = InetAddress.getByName(remoteIp);
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length, address, remotePort);

            while (isRunning) {
                int bytesRead = microphone.read(buffer, 0, buffer.length);
                if (bytesRead > 0) {
                    packet.setData(buffer, 0, bytesRead);
                    udpSocket.send(packet);
                }
            }
        } catch (Exception e) {
            if (isRunning) e.printStackTrace();
        }
    }

    private void receiveAudio() {
        byte[] buffer = new byte[BUFFER_SIZE * 2];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

        while (isRunning) {
            try {
                udpSocket.receive(packet);
                byte[] audioData = Arrays.copyOf(packet.getData(), packet.getLength());

                synchronized (jitterBuffer) {
                    if (jitterBuffer.size() < JITTER_SIZE) {
                        jitterBuffer.offer(audioData);
                    }
                }
            } catch (SocketTimeoutException e) {
                // Таймаут - нормально
            } catch (IOException e) {
                if (isRunning) e.printStackTrace();
            }
        }
    }

    private void playFromJitterBuffer() {
        while (isRunning) {
            byte[] audioData = null;

            synchronized (jitterBuffer) {
                audioData = jitterBuffer.poll();
            }

            if (audioData != null) {
                speaker.write(audioData, 0, audioData.length);
            } else {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    break;
                }
            }
        }
    }

    public void stopStream() {
        System.out.println("[UDP] Остановка аудиопотока...");
        isRunning = false;

        if (sendThread != null) sendThread.interrupt();
        if (receiveThread != null) receiveThread.interrupt();

        if (microphone != null && microphone.isRunning()) {
            microphone.stop();
        }
    }

    public void close() {
        stopStream();
        if (udpSocket != null && !udpSocket.isClosed()) udpSocket.close();
        if (microphone != null) microphone.close();
        if (speaker != null) speaker.close();
    }
}