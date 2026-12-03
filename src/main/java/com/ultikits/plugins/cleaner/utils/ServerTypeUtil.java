package com.ultikits.plugins.cleaner.utils;

import java.lang.reflect.Method;

import org.bukkit.Bukkit;

/**
 * Utility class for detecting server type and providing compatibility methods.
 * Supports Paper, Spigot, and other Bukkit-based servers.
 *
 * @author wisdomme
 * @version 1.0.0
 */
public final class ServerTypeUtil {
    
    private static Boolean isPaper = null;
    private static Boolean isModernPaper = null;
    private static Boolean hasTpsMethod = null;
    private static Method getTpsMethod = null;
    
    private ServerTypeUtil() {
        // Utility class
    }
    
    /**
     * Check if the server is running Paper or a Paper fork.
     * 
     * @return true if Paper is detected
     */
    public static boolean isPaper() {
        if (isPaper == null) {
            try {
                Class.forName("com.destroystokyo.paper.PaperConfig");
                isPaper = true;
            } catch (ClassNotFoundException e) {
                isPaper = false;
            }
        }
        return isPaper;
    }
    
    /**
     * Check if the server is running modern Paper (1.17+).
     * Modern Paper uses io.papermc package structure.
     * 
     * @return true if modern Paper is detected
     */
    public static boolean isModernPaper() {
        if (isModernPaper == null) {
            try {
                Class.forName("io.papermc.paper.configuration.Configuration");
                isModernPaper = true;
            } catch (ClassNotFoundException e) {
                isModernPaper = false;
            }
        }
        return isModernPaper;
    }
    
    /**
     * Check if the server supports getTPS() method.
     * 
     * @return true if getTPS is available
     */
    public static boolean hasTpsMethod() {
        if (hasTpsMethod == null) {
            try {
                getTpsMethod = Bukkit.getServer().getClass().getMethod("getTPS");
                hasTpsMethod = true;
            } catch (NoSuchMethodException e) {
                hasTpsMethod = false;
            }
        }
        return hasTpsMethod;
    }
    
    /**
     * Get server TPS using reflection.
     * Returns [1m, 5m, 15m] TPS values if available.
     * 
     * @return TPS array or null if not available
     */
    public static double[] getServerTps() {
        if (!hasTpsMethod()) {
            return null;
        }
        try {
            return (double[]) getTpsMethod.invoke(Bukkit.getServer());
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * Get server software name for logging.
     * 
     * @return server software name
     */
    public static String getServerSoftware() {
        if (isModernPaper()) {
            return "Paper (Modern)";
        } else if (isPaper()) {
            return "Paper (Legacy)";
        } else {
            return "Spigot/CraftBukkit";
        }
    }
}
