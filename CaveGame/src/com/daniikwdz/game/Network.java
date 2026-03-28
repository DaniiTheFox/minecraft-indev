package com.daniikwdz.game;

public class Network {
    public static String username = "";
    public static String serverIp = "";
    public static int serverPort = 0;
    public static String skinPath = "";
    public static boolean readyToStart = false;
    
    
    public static void reset() {
        username = "";
        serverIp = "";
        serverPort = 0;
        skinPath = "";
        readyToStart = false;
    }
}