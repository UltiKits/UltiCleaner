package com.ultikits.plugins.cleaner;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

public final class CleanerTestFixture extends Handler implements AutoCloseable {
    private static final String PREFIX = "[UltiCleaner] ";
    private final Logger framework = frameworkPlugin().getLogger();
    private final Logger binder = Logger.getLogger(AbstractConfigEntity.class.getName());
    private final List<LogRecord> records = new ArrayList<>();

    public CleanerTestFixture() {
        framework.addHandler(this);
        binder.addHandler(this);
    }

    public static JavaPlugin frameworkPlugin() {
        return (JavaPlugin) Bukkit.getPluginManager().getPlugin("UltiTools");
    }

    public static Path moduleDirectory() {
        return frameworkPlugin().getDataFolder().toPath().resolve("pluginConfig/UltiCleaner");
    }

    public static void fallbackLanguage(String locale) {
        frameworkPlugin().getConfig().set("fallback-language", locale);
    }

    public List<String> moduleLogs(Level level) {
        return records.stream().filter(record -> level.equals(record.getLevel()))
                .map(LogRecord::getMessage).filter(message -> message.startsWith(PREFIX))
                .map(message -> message.substring(PREFIX.length())).toList();
    }

    public List<String> frameworkWarnings() {
        return records.stream().filter(record -> Level.WARNING.equals(record.getLevel()))
                .map(LogRecord::getMessage).filter(message -> message.contains("config/cleaner.yml")
                        && !message.startsWith(PREFIX) && !message.contains("missing from the file"))
                .toList();
    }

    public void clear() {
        records.clear();
    }

    @Override public void publish(LogRecord record) {
        records.add(record);
    }

    @Override public void flush() { }

    @Override public void close() {
        framework.removeHandler(this);
        binder.removeHandler(this);
    }
}
