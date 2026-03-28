package com.daniikwdz.game;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.*;
import java.util.prefs.Preferences;

public class Launcher extends JDialog {
    private JTextField usernameField;
    private JTextField ipField;
    private JTextField portField;
    private JTextField skinUrlField;
    private JButton playButton;
    private JCheckBox rememberCheckBox;
    private JLabel statusLabel;
    
    private Preferences prefs;
    private boolean confirmed = false;
    private String username;
    private String ip;
    private int port;
    private String skinPath;
    
    private static final String DEFAULT_IP = "localhost";
    private static final String DEFAULT_PORT = "12345";
    
    public Launcher(JFrame parent) {
        super(parent, "Cave Game Multiplayer Launcher", true);
        prefs = Preferences.userNodeForPackage(Launcher.class);
        initUI();
        loadSavedSettings();
        setLocationRelativeTo(parent);
    }
    
    private void initUI() {
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        setResizable(false);
        
        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BorderLayout());
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        JPanel formPanel = new JPanel(new GridLayout(4, 2, 5, 5));
        formPanel.setBorder(BorderFactory.createTitledBorder("Connection Settings"));
        
        formPanel.add(new JLabel("Username:"));
        usernameField = new JTextField();
        formPanel.add(usernameField);
        
        formPanel.add(new JLabel("IP Address:"));
        ipField = new JTextField();
        formPanel.add(ipField);
        
        formPanel.add(new JLabel("Port:"));
        portField = new JTextField();
        formPanel.add(portField);
        
        formPanel.add(new JLabel("Skin URL:"));
        skinUrlField = new JTextField();
        formPanel.add(skinUrlField);
        
        mainPanel.add(formPanel, BorderLayout.CENTER);
        
        JPanel bottomPanel = new JPanel();
        bottomPanel.setLayout(new BoxLayout(bottomPanel, BoxLayout.Y_AXIS));
        
        rememberCheckBox = new JCheckBox("Remember settings");
        rememberCheckBox.setAlignmentX(Component.CENTER_ALIGNMENT);
        bottomPanel.add(rememberCheckBox);
        
        playButton = new JButton("Play");
        playButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        playButton.addActionListener(e -> startGame());
        bottomPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        bottomPanel.add(playButton);
        
        statusLabel = new JLabel("Ready");
        statusLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(5, 0, 0, 0));
        bottomPanel.add(statusLabel);
        
        mainPanel.add(bottomPanel, BorderLayout.SOUTH);
        
        add(mainPanel);
        pack();
    }
    
    private void loadSavedSettings() {
        boolean remember = prefs.getBoolean("remember", false);
        rememberCheckBox.setSelected(remember);
        
        if (remember) {
            usernameField.setText(prefs.get("username", "Player" + System.currentTimeMillis() % 1000));
            ipField.setText(prefs.get("ip", DEFAULT_IP));
            portField.setText(prefs.get("port", DEFAULT_PORT));
            skinUrlField.setText(prefs.get("skin_url", ""));
        } else {
            usernameField.setText("Player" + System.currentTimeMillis() % 1000);
            ipField.setText(DEFAULT_IP);
            portField.setText(DEFAULT_PORT);
            skinUrlField.setText("");
        }
    }
    
    private void saveSettings() {
        if (rememberCheckBox.isSelected()) {
            prefs.putBoolean("remember", true);
            prefs.put("username", usernameField.getText().trim());
            prefs.put("ip", ipField.getText().trim());
            prefs.put("port", portField.getText().trim());
            prefs.put("skin_url", skinUrlField.getText().trim());
        } else {
            prefs.putBoolean("remember", false);
        }
    }
    
    private void startGame() {
        username = usernameField.getText().trim();
        ip = ipField.getText().trim();
        String portStr = portField.getText().trim();
        String skinUrl = skinUrlField.getText().trim();
        
        if (username.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter a username", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        if (ip.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter an IP address", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        try {
            port = Integer.parseInt(portStr);
            if (port < 1 || port > 65535) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Invalid port number", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        saveSettings();
        
        statusLabel.setText("Downloading skin...");
        playButton.setEnabled(false);
        
        new Thread(() -> {
            try {
                if (skinUrl != null && !skinUrl.isEmpty()) {
                    downloadSkin(skinUrl, username);
                    skinPath = "skins/" + username + ".png";
                } else {
                    skinPath = "";
                }
                
                SwingUtilities.invokeLater(() -> {
                    confirmed = true;
                    setVisible(false);
                    dispose();
                });
                
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(this, "Failed to download skin: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                    playButton.setEnabled(true);
                    statusLabel.setText("Ready");
                });
            }
        }).start();
    }
    
    private void downloadSkin(String skinUrl, String username) throws Exception {
        URL url = new URL(skinUrl);
        File skinDir = new File("skins");
        if (!skinDir.exists()) {
            skinDir.mkdirs();
        }
        
        String fileName = "skins/" + username + ".png";
        
        try (InputStream in = url.openStream();
             FileOutputStream out = new FileOutputStream(fileName)) {
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = in.read(buffer)) != -1) {
                out.write(buffer, 0, bytesRead);
            }
        }
        
        System.out.println("Skin saved: " + fileName);
    }
    
    public boolean isConfirmed() {
        return confirmed;
    }
    
    public String getUsername() {
        return username;
    }
    
    public String getIp() {
        return ip;
    }
    
    public int getPort() {
        return port;
    }
    
    public String getSkinPath() {
        return skinPath;
    }
}