package ui;

import model.PeerInfo;
import app.P2PVoiceApp;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.util.List;

public class P2PVoiceGUI extends JFrame {
    private P2PVoiceApp app;

    private JTextField nicknameField;
    private JTextField myTcpPortField;
    private JTextField myUdpPortField;
    private JTextField remoteIpField;
    private JTextField remotePortField;

    private JButton startBtn;
    private JButton callBtn;
    private JButton endCallBtn;

    private JTextArea statusArea;
    private DefaultListModel<String> peerListModel;
    private JList<String> peerList;

    private boolean inCall = false;

    public P2PVoiceGUI() {
        initUI();
    }

    private void initUI() {
        setTitle("P2P Голосовые звонки");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(700, 500);
        setLocationRelativeTo(null);
        setResizable(false);

        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        mainPanel.setBackground(new Color(240, 240, 240));

        mainPanel.add(createMySettingsPanel());
        mainPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        mainPanel.add(createManualCallPanel());
        mainPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        mainPanel.add(createPeersPanel());
        mainPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        mainPanel.add(createMsgPanel());
        mainPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        mainPanel.add(createStatusPanel());

        add(mainPanel);
        setVisible(true);
    }

    private JPanel createMySettingsPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        panel.setBorder(BorderFactory.createTitledBorder("Мои настройки"));
        panel.setBackground(Color.WHITE);

        panel.add(new JLabel("Ник:"));
        nicknameField = new JTextField("User", 8);
        panel.add(nicknameField);

        panel.add(new JLabel("TCP:"));
        myTcpPortField = new JTextField("5000", 5);
        panel.add(myTcpPortField);

        panel.add(new JLabel("UDP:"));
        myUdpPortField = new JTextField("5001", 5);
        panel.add(myUdpPortField);

        startBtn = new JButton("Запустить");
        startBtn.setBackground(new Color(50, 200, 50));
        startBtn.addActionListener(e -> startListening());
        panel.add(startBtn);

        return panel;
    }

    private JPanel createManualCallPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        panel.setBorder(BorderFactory.createTitledBorder("Ручной вызов"));
        panel.setBackground(Color.WHITE);

        panel.add(new JLabel("IP:"));
        remoteIpField = new JTextField(14);
        panel.add(remoteIpField);

        panel.add(new JLabel("Порт:"));
        remotePortField = new JTextField("5000", 5);
        panel.add(remotePortField);

        callBtn = new JButton("Позвонить");
        callBtn.setEnabled(false);
        callBtn.addActionListener(e -> callManual());
        panel.add(callBtn);

        endCallBtn = new JButton("Завершить");
        endCallBtn.setEnabled(false);
        endCallBtn.addActionListener(e -> endCall());
        panel.add(endCallBtn);

        return panel;
    }

    private JPanel createPeersPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Доступные"));
        panel.setBackground(Color.WHITE);
        panel.setPreferredSize(new Dimension(680, 100));

        peerListModel = new DefaultListModel<>();
        peerList = new JList<>(peerListModel);
        peerList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scrollPane = new JScrollPane(peerList);
        panel.add(scrollPane, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        JButton callFromListBtn = new JButton("Позвонить выбранному");
        callFromListBtn.addActionListener(e -> callSelected());
        btnPanel.add(callFromListBtn);
        panel.add(btnPanel, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel createMsgPanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 0));
        panel.setBorder(BorderFactory.createTitledBorder("Сообщение"));
        panel.setBackground(Color.WHITE);
        panel.setMaximumSize(new Dimension(680, 50));

        JTextField messageField = new JTextField();
        JButton sendMsgBtn = new JButton("Отправить");
        sendMsgBtn.addActionListener(e -> {
            String msg = messageField.getText().trim();
            if (!msg.isEmpty() && app != null && inCall) {
                app.sendTextMessage(msg);
                messageField.setText("");
            }
        });
        messageField.addActionListener(e -> sendMsgBtn.doClick());

        panel.add(messageField, BorderLayout.CENTER);
        panel.add(sendMsgBtn, BorderLayout.EAST);

        return panel;
    }

    private JPanel createStatusPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Статус"));

        statusArea = new JTextArea(6, 50);
        statusArea.setEditable(false);
        statusArea.setFont(new Font("Dialog", Font.PLAIN, 12));
        statusArea.setBackground(Color.WHITE);  // белый фон
        statusArea.setForeground(Color.BLACK);  // черный текст
        statusArea.setText("Ожидание вызова...\n");

        JScrollPane scrollPane = new JScrollPane(statusArea);
        panel.add(scrollPane, BorderLayout.CENTER);

        return panel;
    }

    private void startListening() {
        String nickname = nicknameField.getText().trim();
        if (nickname.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Введите ник!");
            return;
        }

        try {
            int tcpPort = Integer.parseInt(myTcpPortField.getText());
            int udpPort = Integer.parseInt(myUdpPortField.getText());

            app = new P2PVoiceApp(nickname, tcpPort, udpPort, this);
            app.start();

            startBtn.setEnabled(false);
            callBtn.setEnabled(true);

            updateStatus("Ожидание вызова...");

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Ошибка: " + e.getMessage());
        }
    }

    private void callManual() {
        String ip = remoteIpField.getText().trim();
        String portStr = remotePortField.getText().trim();

        if (ip.isEmpty() || portStr.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Введите IP и порт!");
            return;
        }

        try {
            int port = Integer.parseInt(portStr);
            updateStatus("Звонок на " + ip + ":" + port + "...");
            app.initiateCallManual(ip, port);
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Неверный порт!");
        }
    }

    private void callSelected() {
        String selected = peerList.getSelectedValue();
        if (selected != null && app != null) {
            String name = selected.split(" ")[0];
            for (PeerInfo peer : app.getDiscoveredPeers()) {
                if (peer.getName().equals(name)) {
                    updateStatus("Звонок " + peer.getName() + "...");
                    app.initiateCall(peer);
                    break;
                }
            }
        }
    }

    private void endCall() {
        if (app != null) {
            app.stopCall();
        }
    }

    public boolean showIncomingCallDialog(String callerName) {
        util.NotificationUtil.playIncomingCallSound();

        JDialog dialog = new JDialog(this, "Входящий звонок", true);
        dialog.setSize(280, 120);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout(10, 10));

        JLabel label = new JLabel("Входящий звонок от " + callerName, SwingConstants.CENTER);
        dialog.add(label, BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel(new FlowLayout());

        final boolean[] accepted = {false};

        JButton acceptBtn = new JButton("Принять");
        acceptBtn.addActionListener(e -> {
            accepted[0] = true;
            dialog.dispose();
        });

        JButton rejectBtn = new JButton("Отклонить");
        rejectBtn.addActionListener(e -> {
            accepted[0] = false;
            dialog.dispose();
        });

        buttonPanel.add(acceptBtn);
        buttonPanel.add(rejectBtn);
        dialog.add(buttonPanel, BorderLayout.SOUTH);

        setExtendedState(JFrame.NORMAL);
        toFront();
        requestFocus();

        dialog.setVisible(true);

        return accepted[0];
    }

    public void updatePeerList(List<PeerInfo> peers) {
        SwingUtilities.invokeLater(() -> {
            peerListModel.clear();
            for (PeerInfo peer : peers) {
                peerListModel.addElement(peer.toString());
            }
        });
    }

    public void updateStatus(String status) {
        SwingUtilities.invokeLater(() -> {
            String timestamp = new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date());
            statusArea.append("[" + timestamp + "] " + status + "\n");
            statusArea.setCaretPosition(statusArea.getDocument().getLength());
        });
    }

    public void onCallStarted() {
        SwingUtilities.invokeLater(() -> {
            inCall = true;
            endCallBtn.setEnabled(true);
            callBtn.setEnabled(false);
            updateStatus("Разговор идёт...");
        });
    }

    public void onCallEnded() {
        SwingUtilities.invokeLater(() -> {
            inCall = false;
            endCallBtn.setEnabled(false);
            callBtn.setEnabled(true);
            updateStatus("Ожидание вызова...");
        });
    }

    public void showMessage(String message) {
        updateStatus("Собеседник: " + message);
        Toolkit.getDefaultToolkit().beep();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception e) {
                e.printStackTrace();
            }
            new P2PVoiceGUI();
        });
    }
}