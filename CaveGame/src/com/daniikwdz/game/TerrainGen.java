package com.daniikwdz.game;

import java.io.*;
import java.net.URL;
import java.net.URLDecoder;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class TerrainGen {
    public int TG_MOUNTAIN_HG = 60;
    public int TG_BIOME_DESERT = 0;
    public int TG_BIOME_VALLEY = 1;
    public int TG_BIOME_MOUNTN = 2;
    
    private static final String ASSETS_PATH = "structures/";
    private static final String BMC_EXTENSION = ".bmc";
    private static final double BIOME_OCTAVE1 = 0.5;
    private static final double BIOME_OCTAVE2 = 1.0;
    private static final double BIOME_OCTAVE3 = 2.0;
    private static final double HEIGHT_OCTAVE1 = 0.8;
    private static final double HEIGHT_OCTAVE2 = 1.6;
    private static final double HEIGHT_OCTAVE3 = 3.2;
    private static final double HEIGHT_OCTAVE4 = 6.4;
    
    public static int Loaded_Structures = 0;
    public static List<List<Object[]>> World_Structures;
    
    static {
        World_Structures = loadStructures();
    }
    
    public TerrainGen() {}
    
    public void setTerrainGen(int _mh, int _cl, int _dmin, int _dmax) {
        TG_MOUNTAIN_HG = 10;
    }
    
    private static List<List<Object[]>> loadStructures() {
        List<List<Object[]>> structures = new ArrayList<>();
        System.out.println("Loading all BMC Structures....");
        
        try {
            ClassLoader classLoader = TerrainGen.class.getClassLoader();
            URL resource = classLoader.getResource(ASSETS_PATH);
            
            if (resource == null) {
                System.err.println("JAR File is incomplete. Missing: " + ASSETS_PATH);
                return structures;
            }
            
            if ("file".equals(resource.getProtocol())) {
                loadFromDirectory(resource, structures);
            } else if ("jar".equals(resource.getProtocol())) {
                loadFromJar(resource, structures);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return structures;
    }
    
    private static void loadFromDirectory(URL resource, List<List<Object[]>> structures) throws Exception {
        File folder = new File(resource.toURI());
        if (folder.exists() && folder.isDirectory()) {
            File[] files = folder.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.getName().endsWith(BMC_EXTENSION)) {
                        structures.add(loadStructure(file.getName()));
                    }
                }
            }
        }
    }
    
    private static void loadFromJar(URL resource, List<List<Object[]>> structures) throws Exception {
        String jarPath = resource.getPath().substring(5, resource.getPath().indexOf("!"));
        try (JarFile jar = new JarFile(URLDecoder.decode(jarPath, "UTF-8"))) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String name = entry.getName();
                if (name.startsWith(ASSETS_PATH) && name.endsWith(BMC_EXTENSION)) {
                    String fileName = name.substring(ASSETS_PATH.length());
                    structures.add(loadStructure(fileName));
                }
            }
        }
    }
    
    private static List<Object[]> loadStructure(String filename) {
        List<Object[]> structure = new ArrayList<>();
        String fullPath = ASSETS_PATH + filename;
        
        try (InputStream inputStream = TerrainGen.class.getClassLoader().getResourceAsStream(fullPath);
             BufferedReader br = new BufferedReader(new InputStreamReader(Objects.requireNonNull(inputStream)))) {
            
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(" ");
                if (parts.length == 4) {
                    structure.add(new Object[]{
                        Integer.parseInt(parts[0]),
                        Integer.parseInt(parts[1]),
                        Integer.parseInt(parts[2]),
                        parts[3]
                    });
                }
            }
            Loaded_Structures++;
        } catch (IOException e) {
            e.printStackTrace();
        }
        
        return structure;
    }
    
    public static Block createBlockFromName(String blockName, int x, int y, int z) {
        try {
            Class<?> clazz = Class.forName("blocks." + blockName);
            if (Block.class.isAssignableFrom(clazz)) {
                return (Block) clazz.getConstructor(int.class, int.class, int.class).newInstance(x, y, z);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
    
    public int generateTerrainHeight_Generic(double worldX, double worldZ) {
        double wx = worldX * 0.11;
        double wz = worldZ * 0.11;
        
        double baseHeight = PerlinNoise3D.noise(wx, 0, wz) * TG_MOUNTAIN_HG + 63;
        double detail1 = PerlinNoise3D.noise(wx, 100, wz) * 10;
        double detail2 = PerlinNoise3D.noise(worldX * 0.12, 200, worldZ * 0.12) * 5;
        
        int height = (int)(baseHeight + detail1 + detail2);
        return height < 1 ? 1 : (height > 255 ? 255 : height);
    }
    
    public static void pasteStructure(Chunk _world, int baseX, int baseY, int baseZ, int structureID) {
        if (structureID >= World_Structures.size()) return;
        
        List<Object[]> structure = World_Structures.get(structureID);
        if (structure == null) return;
        
        for (Object[] data : structure) {
            int x = (int) data[0];
            int y = (int) data[1];
            int z = (int) data[2];
            String blockName = (String) data[3];
            
            int worldX = baseX + x;
            int worldY = baseY + y;
            int worldZ = baseZ + z;
            
            if (worldX > 0 && worldX < 16 && worldY > 0 && worldY < 255 && worldZ > 0 && worldZ < 16) {
                Block block = createBlockFromName(blockName, worldX, worldY, worldZ);
                if (block != null) {
                    _world._data[worldX][worldY][worldZ] = block;
                }
            }
        }
    }
    
    public double generateBiomeNoise(double x, double z) {
        double noise = PerlinNoise3D.noise(x * BIOME_OCTAVE1, z * BIOME_OCTAVE1, 0);
        noise += PerlinNoise3D.noise(x * BIOME_OCTAVE2, z * BIOME_OCTAVE2, 0) * 0.5;
        noise += PerlinNoise3D.noise(x * BIOME_OCTAVE3, z * BIOME_OCTAVE3, 0) * 0.25;
        
        noise /= 1.75;
        return noise > 1 ? 1 : (noise < -1 ? -1 : noise);
    }
    
    public double generateTerrainHeight_Generic_Double(double x, double z) {
        double noise = PerlinNoise3D.noise(x * HEIGHT_OCTAVE1, z * HEIGHT_OCTAVE1, 0);
        noise += PerlinNoise3D.noise(x * HEIGHT_OCTAVE2, z * HEIGHT_OCTAVE2, 0) * 0.5;
        noise += PerlinNoise3D.noise(x * HEIGHT_OCTAVE3, z * HEIGHT_OCTAVE3, 0) * 0.25;
        noise += PerlinNoise3D.noise(x * HEIGHT_OCTAVE4, z * HEIGHT_OCTAVE4, 0) * 0.125;
        
        noise /= 1.875;
        return noise > 1 ? 1 : (noise < -1 ? -1 : noise);
    }
}