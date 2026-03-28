package com.daniikwdz.game;

import java.util.*;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.util.texture.Texture;

public class Chunk {
    public int Global_X = 0;
    public int Global_Y = 0;
    Block[][][] _data = new Block[16][255][16];
    TerrainGen _noiser = new TerrainGen();
    public int seaLevel = 48;
    public int beachThreshold = 1;
    Random random = new Random();
    
    public boolean needsUpdate = true;
    
    private static final double SCALE = 0.12;
    private static final double CAVE_SCALE = 0.5;
    private static final double BIOME_SCALE = 0.07;
    
    private static final float[][][] FACE_POSITIONS = {
        {{0,0,1},{0,1,1},{0,1,0},{0,0,1},{0,1,0},{0,0,0}},
        {{1,0,0},{1,1,0},{1,1,1},{1,0,0},{1,1,1},{1,0,1}},
        {{0,0,0},{0,1,0},{1,1,0},{0,0,0},{1,1,0},{1,0,0}},
        {{1,0,1},{1,1,1},{0,1,1},{1,0,1},{0,1,1},{0,0,1}},
        {{0,0,0},{1,0,0},{1,0,1},{0,0,0},{1,0,1},{0,0,1}},
        {{0,1,1},{1,1,1},{1,1,0},{0,1,1},{1,1,0},{0,1,0}}
    };
    
    private static final float[][] NORMALS = {
        {-1,0,0}, {1,0,0}, {0,0,-1}, {0,0,1}, {0,-1,0}, {0,1,0}
    };
    
    private int[][] cachedHeights;
    private double[][] cachedBiomeNoise;
    
    private List<MaterialGroup> materialGroups = new ArrayList<>();
    
    private static class MaterialGroup {
        int textureIndex;
        List<Float> vertices = new ArrayList<>();
        List<Float> uvs = new ArrayList<>();
        List<Float> normals = new ArrayList<>();
        int vboVertexId = -1;
        int vboUvId = -1;
        int vboNormalId = -1;
        int vertexCount = 0;
        
        MaterialGroup(int textureIndex) {
            this.textureIndex = textureIndex;
        }
        
        void addFace(float[] verts, float[] uv, float[] normal) {
            for (float v : verts) vertices.add(v);
            for (float u : uv) uvs.add(u);
            for (float n : normal) normals.add(n);
            vertexCount += 6;
        }
        
        boolean isEmpty() { return vertices.isEmpty(); }
        
        void uploadToGPU(GL2 gl) {
            if (isEmpty()) return;
            
            int[] buffers = new int[3];
            gl.glGenBuffers(3, buffers, 0);
            
            vboVertexId = buffers[0];
            vboUvId = buffers[1];
            vboNormalId = buffers[2];
            
            float[] vertArray = new float[vertices.size()];
            for (int i = 0; i < vertices.size(); i++) vertArray[i] = vertices.get(i);
            float[] uvArray = new float[uvs.size()];
            for (int i = 0; i < uvs.size(); i++) uvArray[i] = uvs.get(i);
            float[] normalArray = new float[normals.size()];
            for (int i = 0; i < normals.size(); i++) normalArray[i] = normals.get(i);
            
            gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, vboVertexId);
            gl.glBufferData(GL2.GL_ARRAY_BUFFER, vertArray.length * 4, java.nio.FloatBuffer.wrap(vertArray), GL2.GL_STATIC_DRAW);
            
            gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, vboUvId);
            gl.glBufferData(GL2.GL_ARRAY_BUFFER, uvArray.length * 4, java.nio.FloatBuffer.wrap(uvArray), GL2.GL_STATIC_DRAW);
            
            gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, vboNormalId);
            gl.glBufferData(GL2.GL_ARRAY_BUFFER, normalArray.length * 4, java.nio.FloatBuffer.wrap(normalArray), GL2.GL_STATIC_DRAW);
            
            gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
            
            vertices.clear();
            uvs.clear();
            normals.clear();
        }
        
        void draw(GL2 gl) {
            if (vboVertexId == -1 || vertexCount == 0) return;
            
            if (textureIndex >= 0 && textureIndex < Textures.textures.size()) {
                Texture tex = Textures.textures.get(textureIndex);
                if (tex != null) {
                    gl.glBindTexture(GL2.GL_TEXTURE_2D, tex.getTextureObject());
                } else {
                    return;
                }
            } else {
                return;
            }
            
            gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
            gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
            gl.glEnableClientState(GL2.GL_NORMAL_ARRAY);
            
            gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, vboVertexId);
            gl.glVertexPointer(3, GL2.GL_FLOAT, 0, 0);
            
            gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, vboUvId);
            gl.glTexCoordPointer(2, GL2.GL_FLOAT, 0, 0);
            
            gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, vboNormalId);
            gl.glNormalPointer(GL2.GL_FLOAT, 0, 0);
            
            gl.glDrawArrays(GL2.GL_TRIANGLES, 0, vertexCount);
            
            gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
            gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
            gl.glDisableClientState(GL2.GL_NORMAL_ARRAY);
            
            gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
        }
        
        void cleanup(GL2 gl) {
            if (vboVertexId != -1) {
                int[] buffers = {vboVertexId, vboUvId, vboNormalId};
                gl.glDeleteBuffers(3, buffers, 0);
                vboVertexId = -1;
                vboUvId = -1;
                vboNormalId = -1;
                vertexCount = 0;
            }
        }
    }
    
    public Chunk(int x, int y) {
        Global_X = x;
        Global_Y = y;
    }
    
    public void chunkGenerate() {
        if (cachedHeights == null) {
            generateHeightCache();
        }
        
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int height = cachedHeights[x][z];
                double biomeNoise = cachedBiomeNoise[x][z];
                double worldX = ((Global_X << 4) + x) * SCALE;
                double worldZ = ((Global_Y << 4) + z) * SCALE;
                
                generateTerrainColumn(x, z, height, biomeNoise, worldX, worldZ);
                generateWaterColumn(x, z, height);
                
                boolean isLandBiome = biomeNoise > -0.1 && biomeNoise < 0.6;
                if (isLandBiome) {
                    generateVegetation(x, z, height);
                    tryPlaceStructure(x, z, height);
                }
            }
        }
        
        cachedHeights = null;
        cachedBiomeNoise = null;
        needsUpdate = true;
    }
    
    private void generateHeightCache() {
        cachedHeights = new int[16][16];
        cachedBiomeNoise = new double[16][16];
        
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                double worldX = ((Global_X << 4) + x) * SCALE;
                double worldZ = ((Global_Y << 4) + z) * SCALE;
                double biomeX = ((Global_X << 4) + x) * BIOME_SCALE;
                double biomeZ = ((Global_Y << 4) + z) * BIOME_SCALE;
                
                double heightNoise = _noiser.generateTerrainHeight_Generic_Double(worldX, worldZ);
                double biomeNoise = _noiser.generateBiomeNoise(biomeX, biomeZ);
                
                cachedBiomeNoise[x][z] = biomeNoise;
                cachedHeights[x][z] = getHeightByBiome(heightNoise, biomeNoise);
            }
        }
        
        smoothHeights();
    }
    
    private void smoothHeights() {
        int[][] smoothed = new int[16][16];
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int sum = cachedHeights[x][z] << 2;
                int count = 4;
                if (x > 0) { sum += cachedHeights[x-1][z]; count++; }
                if (x < 15) { sum += cachedHeights[x+1][z]; count++; }
                if (z > 0) { sum += cachedHeights[x][z-1]; count++; }
                if (z < 15) { sum += cachedHeights[x][z+1]; count++; }
                smoothed[x][z] = sum / count;
            }
        }
        cachedHeights = smoothed;
    }
    
    private void generateTerrainColumn(int x, int z, int height, double biomeNoise, double worldX, double worldZ) {
        boolean isBeach = height <= seaLevel + beachThreshold;
        
        for (int y = 0; y <= height; y++) {
            double caveDensity = PerlinNoise3D.noise(worldX, y * CAVE_SCALE, worldZ);
            if (caveDensity >= 0.4) continue;
            
            boolean isCaveLayer = caveDensity > 0.11 && caveDensity < 0.3;
            boolean isStoneLayer = y < height - 2;
            boolean isTopLayer = y == height;
            
            Block block;
            
            if (isCaveLayer) {
                block = isBeach ? new blocks.gravel(x, y, z) : new blocks.dirt(x, y, z);
            } else if (isStoneLayer) {
                block = new blocks.stone(x, y, z);
            } else if (isBeach && isTopLayer) {
                block = new blocks.sand(x, y, z);
            } else if (isTopLayer && height > seaLevel + beachThreshold) {
                block = new blocks.grass(x, y, z);
            } else {
                block = new blocks.dirt(x, y, z);
            }
            
            _data[x][y][z] = block;
        }
    }
    
    private void generateWaterColumn(int x, int z, int height) {
        for (int y = height; y <= seaLevel; y++) {
            Block block = _data[x][y][z];
            if (block == null || block instanceof blocks.sand) {
                _data[x][y][z] = new blocks.water(x, y, z);
            }
        }
    }
    
    private void generateVegetation(int x, int z, int height) {
        if (!shouldGenerateVegetation(x, height, z)) return;
        
        int r = random.nextInt(10);
        Block veg = null;
        if (r == 0) veg = new blocks.weeds(x, height + 1, z);
        else if (r == 1) veg = new blocks.flower(x, height + 1, z);
        else if (r == 2) veg = new blocks.rose(x, height + 1, z);
        
        if (veg != null) _data[x][height + 1][z] = veg;
    }
    
    private void tryPlaceStructure(int x, int z, int height) {
        if (!shouldPlaceStructure(x, height, z)) return;
        int id = random.nextInt(50);
        if (id < TerrainGen.Loaded_Structures) {
            _noiser.pasteStructure(this, x, height, z, id);
        }
    }
    
    private int getHeightByBiome(double heightNoise, double biomeNoise) {
        int sl = this.seaLevel;
        
        if (biomeNoise < -0.55) {
            return sl - 12 + (int)((heightNoise + 1) / 2 * 10);
        }
        else if (biomeNoise < -0.35) {
            double t = (biomeNoise + 0.55) / 0.2;
            int alturaOceano = sl - 12 + (int)((heightNoise + 1) / 2 * 10);
            int alturaAguas = sl - 3 + (int)((heightNoise + 1) / 2 * 6);
            return (int)(alturaOceano * (1 - t) + alturaAguas * t);
        }
        else if (biomeNoise < -0.15) {
            return sl - 3 + (int)((heightNoise + 1) / 2 * 6);
        }
        else if (biomeNoise < 0.0) {
            double t = (biomeNoise + 0.15) / 0.15;
            int alturaAguas = sl - 3 + (int)((heightNoise + 1) / 2 * 6);
            int alturaPlaya = sl + 2 + (int)(heightNoise * 2);
            return (int)(alturaAguas * (1 - t) + alturaPlaya * t);
        }
        else if (biomeNoise < 0.2) {
            return sl + 2 + (int)(heightNoise * 2);
        }
        else if (biomeNoise < 0.35) {
            double t = (biomeNoise - 0.2) / 0.15;
            int alturaPlaya = sl + 2 + (int)(heightNoise * 2);
            int alturaPlanicie = sl + 8 + (int)(heightNoise * 1);
            return (int)(alturaPlaya * (1 - t) + alturaPlanicie * t);
        }
        else if (biomeNoise < 0.5) {
            return sl + 8 + (int)(heightNoise * 1);
        }
        else if (biomeNoise < 0.65) {
            double t = (biomeNoise - 0.5) / 0.15;
            int alturaPlanicie = sl + 8 + (int)(heightNoise * 1);
            int alturaColinas = sl + 18 + (int)(heightNoise * 6);
            return (int)(alturaPlanicie * (1 - t) + alturaColinas * t);
        }
        else if (biomeNoise < 0.8) {
            return sl + 18 + (int)(heightNoise * 6);
        }
        else {
            double t = Math.min(1, (biomeNoise - 0.8) / 0.2);
            int alturaColinas = sl + 18 + (int)(heightNoise * 6);
            int alturaMontanas = sl + 35 + (int)(Math.max(0, heightNoise) * 20);
            return (int)(alturaColinas * (1 - t) + alturaMontanas * t);
        }
    }
    
    private boolean shouldGenerateVegetation(int x, int h, int z) {
        return h > seaLevel + beachThreshold
            && _data[x][h][z] instanceof blocks.grass
            && !(_data[x][h-1][z] instanceof Fluid)
            && !(_data[x][h-1][z] instanceof blocks.sand);
    }
    
    private boolean shouldPlaceStructure(int x, int h, int z) {
        return x > 4 && x < 14 && z > 4 && z < 14
            && _data[x][h-1][z] != null
            && !(_data[x][h-1][z] instanceof Fluid)
            && !(_data[x][h-1][z] instanceof blocks.sand);
    }
    
    private int getBlockTextureId(Block block, int face) {
        if (block.has_many_textures) {
            switch (face) {
                case 0: case 1: case 2: case 3: return block.getTextureID_A();
                case 4: return block.getTextureID_B();
                case 5: return block.getTextureID_C();
                default: return block.getTextureID();
            }
        }
        return block.getTextureID();
    }
    
    public void chunkUpdate() {
        if (!needsUpdate) return;
        
        for (MaterialGroup group : materialGroups) {
            if (group.vboVertexId != -1) {
                // Cleanup will be done in cleanup() method with GL context
            }
        }
        materialGroups.clear();
        
        Map<Integer, MaterialGroup> tempGroups = new HashMap<>();
        
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 255; y++) {
                for (int z = 0; z < 16; z++) {
                    Block block = _data[x][y][z];
                    if (block == null) continue;
                    
                    if (block instanceof Cross) {
                        addCrossToGroup(tempGroups, x, y, z, block);
                        continue;
                    }
                    
                    for (int face = 0; face < 6; face++) {
                    	
                    	if (!(block instanceof Fluid)) {
                    		if (isFaceVisible(x, y, z, face)) {
                            	addFaceToGroup(tempGroups, x, y, z, face, block);                        	
                            }
                    	} else {
                    		if (isFluidVisible(x, y, z, face)) {
                            	addFaceToGroup(tempGroups, x, y, z, face, block);                        	
                            }
                    	}
                    }
                }
            }
        }
        
        materialGroups.clear();
        for (MaterialGroup group : tempGroups.values()) {
            if (!group.isEmpty()) {
                materialGroups.add(group);
            }
        }
        
        needsUpdate = false;
    }
    
    private boolean isFaceVisible(int x, int y, int z, int face) {
        int nx = x, ny = y, nz = z;
        switch (face) {
            case 0: nx--; break;
            case 1: nx++; break;
            case 2: nz--; break;
            case 3: nz++; break;
            case 4: ny--; break;
            case 5: ny++; break;
        }
        
        if (nx < 0 || nx >= 16 || nz < 0 || nz >= 16 || ny < 0 || ny >= 255) return true;
        
        Block neighbor = _data[nx][ny][nz];
        return neighbor == null || neighbor instanceof Fluid || neighbor instanceof Cross;
    }
    
    private boolean isFluidVisible(int x, int y, int z, int face) {
        int nx = x, ny = y, nz = z;
        switch (face) {
            case 0: nx--; break;
            case 1: nx++; break;
            case 2: nz--; break;
            case 3: nz++; break;
            case 4: ny--; break;
            case 5: ny++; break;
        }
        
        if (nx < 0 || nx >= 16 || nz < 0 || nz >= 16 || ny < 0 || ny >= 255) return false;
        
        Block neighbor = _data[nx][ny][nz];
        return neighbor == null || neighbor instanceof Cross;
    }
    
    private void addFaceToGroup(Map<Integer, MaterialGroup> groups, int x, int y, int z, int face, Block block) {
        int texId = getBlockTextureId(block, face);
        
        MaterialGroup group = groups.get(texId);
        if (group == null) {
            group = new MaterialGroup(texId);
            groups.put(texId, group);
        }
        
        float[][] basePos = FACE_POSITIONS[face];
        float[] verts = new float[18];
        for (int i = 0; i < 6; i++) {
            verts[i*3] = x + basePos[i][0];
            verts[i*3+1] = y + basePos[i][1];
            verts[i*3+2] = z + basePos[i][2];
        }
        
        float[] uv = (face <= 3) ? 
            new float[]{1,0,1,1,0,1,1,0,0,1,0,0} : 
            new float[]{0,0,1,0,1,1,0,0,1,1,0,1};
        
        group.addFace(verts, uv, NORMALS[face]);
    }
    
    private void addCrossToGroup(Map<Integer, MaterialGroup> groups, int x, int y, int z, Block block) {
        int texId = block.getTextureID();
        
        MaterialGroup group = groups.get(texId);
        if (group == null) {
            group = new MaterialGroup(texId);
            groups.put(texId, group);
        }
        
        float cx = x + 0.5f;
        float cy = y + 0.5f;
        float cz = z + 0.5f;
        
        float[][][] crossVerts = {
            {{cx-0.5f, cy+0.5f, cz}, {cx+0.5f, cy+0.5f, cz}, {cx+0.5f, cy-0.5f, cz}, {cx-0.5f, cy+0.5f, cz}, {cx+0.5f, cy-0.5f, cz}, {cx-0.5f, cy-0.5f, cz}},
            {{cx+0.5f, cy+0.5f, cz}, {cx-0.5f, cy+0.5f, cz}, {cx-0.5f, cy-0.5f, cz}, {cx+0.5f, cy+0.5f, cz}, {cx-0.5f, cy-0.5f, cz}, {cx+0.5f, cy-0.5f, cz}},
            {{cx, cy+0.5f, cz-0.5f}, {cx, cy+0.5f, cz+0.5f}, {cx, cy-0.5f, cz+0.5f}, {cx, cy+0.5f, cz-0.5f}, {cx, cy-0.5f, cz+0.5f}, {cx, cy-0.5f, cz-0.5f}},
            {{cx, cy+0.5f, cz+0.5f}, {cx, cy+0.5f, cz-0.5f}, {cx, cy-0.5f, cz-0.5f}, {cx, cy+0.5f, cz+0.5f}, {cx, cy-0.5f, cz-0.5f}, {cx, cy-0.5f, cz+0.5f}}
        };
        
        float[] uv = {1,0,1,1,0,1,1,0,0,1,0,0};
        
        for (float[][] vertSet : crossVerts) {
            float[] verts = new float[18];
            for (int i = 0; i < 6; i++) {
                verts[i*3] = vertSet[i][0];
                verts[i*3+1] = vertSet[i][1];
                verts[i*3+2] = vertSet[i][2];
            }
            group.addFace(verts, uv, new float[]{0,0,1});
        }
    }
    
    public void chunkDraw(GL2 gl) {
        if (needsUpdate) {
            chunkUpdate();
        }
        
        for (MaterialGroup group : materialGroups) {
            if (group.vboVertexId == -1 && !group.isEmpty()) {
                group.uploadToGPU(gl);
            }
        }
        
        gl.glPushMatrix();
        gl.glTranslatef(Global_X << 4, 0, Global_Y << 4);
        
        gl.glEnable(GL2.GL_ALPHA_TEST);
        gl.glAlphaFunc(GL2.GL_GREATER, 0.5f);
        gl.glEnable(GL2.GL_BLEND);
        gl.glBlendFunc(GL2.GL_SRC_ALPHA, GL2.GL_ONE_MINUS_SRC_ALPHA);
        
        gl.glColor3f(1, 1, 1);
        
        for (MaterialGroup group : materialGroups) {
            group.draw(gl);
        }
        
        gl.glPopMatrix();
    }
    
    public void cleanup(GL2 gl) {
        for (MaterialGroup group : materialGroups) {
            group.cleanup(gl);
        }
        materialGroups.clear();
    }
}