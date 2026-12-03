package com.ultikits.plugins.cleaner;

import com.ultikits.plugins.cleaner.utils.ServerTypeUtil;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Server;
import org.bukkit.World;

import java.lang.reflect.Field;

import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

public final class UltiCleanerTestHelper {
    private UltiCleanerTestHelper() { }

    public static void setUp() throws Exception {
        setStaticField(Bukkit.class, "server", mock(Server.class));
        setStaticField(ServerTypeUtil.class, "hasTpsMethod", false);
    }

    public static void tearDown() throws Exception {
        setStaticField(Bukkit.class, "server", null);
        for (String field : new String[]{"hasTpsMethod", "getTpsMethod", "isPaper", "isModernPaper", "getChunkAtAsyncMethod"}) {
            setStaticField(ServerTypeUtil.class, field, null);
        }
    }

    public static World createMockWorld(String name) {
        World world = mock(World.class);
        lenient().when(world.getName()).thenReturn(name);
        lenient().when(world.getLoadedChunks()).thenReturn(new Chunk[0]);
        return world;
    }

    /**
     * Create a mock Chunk.
     */
    public static Chunk createMockChunk(World world, int x, int z) {
        Chunk chunk = mock(Chunk.class);
        lenient().when(chunk.getWorld()).thenReturn(world);
        lenient().when(chunk.getX()).thenReturn(x);
        lenient().when(chunk.getZ()).thenReturn(z);
        lenient().when(chunk.isLoaded()).thenReturn(true);
        lenient().when(chunk.isForceLoaded()).thenReturn(false);
        lenient().when(chunk.getEntities()).thenReturn(new org.bukkit.entity.Entity[0]);
        return chunk;
    }

    // --- Reflection ---

    public static void setStaticField(Class<?> clazz, String fieldName, Object value)
            throws Exception {
        Field field = clazz.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(null, value);
    }

}
