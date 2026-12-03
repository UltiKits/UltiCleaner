package com.ultikits.plugins.cleaner;

import com.ultikits.plugins.cleaner.utils.ServerTypeUtil;
import org.bukkit.Bukkit;
import org.bukkit.Server;

import java.lang.reflect.Field;

import static org.mockito.Mockito.mock;

public final class UltiCleanerTestHelper {
    private UltiCleanerTestHelper() { }

    public static void setUp() throws Exception {
        setStaticField(Bukkit.class, "server", mock(Server.class));
        setStaticField(ServerTypeUtil.class, "hasTpsMethod", false);
    }

    public static void tearDown() throws Exception {
        setStaticField(Bukkit.class, "server", null);
        for (String field : new String[]{"hasTpsMethod", "getTpsMethod", "isPaper", "isModernPaper"}) {
            setStaticField(ServerTypeUtil.class, field, null);
        }
    }

    // --- Reflection ---

    public static void setStaticField(Class<?> clazz, String fieldName, Object value)
            throws Exception {
        Field field = clazz.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(null, value);
    }

}
