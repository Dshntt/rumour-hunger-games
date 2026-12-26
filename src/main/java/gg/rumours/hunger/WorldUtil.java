package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;

/** Copies a template world to a fresh match world and deletes it again afterwards (= automatic map reset). */
public final class WorldUtil {
    private WorldUtil() {}

    /** Finds a world's folder: loaded world first, then the classic layout, then world/dimensions/&lt;namespace&gt;/&lt;name&gt; (newer Paper). */
    public static File folderOf(String name) {
        World loaded = Bukkit.getWorld(name);
        if (loaded != null) return loaded.getWorldFolder();
        File classic = new File(Bukkit.getWorldContainer(), name);
        if (classic.isDirectory()) return classic;
        List<File> levels = new ArrayList<>();
        if (!Bukkit.getWorlds().isEmpty()) levels.add(new File(Bukkit.getWorldContainer(), Bukkit.getWorlds().get(0).getName()));
        levels.add(new File(Bukkit.getWorldContainer(), "world"));
        for (File lvl : levels) {
            File dims = new File(lvl, "dimensions");
            File[] spaces = dims.listFiles(File::isDirectory);
            if (spaces == null) continue;
            for (File ns : spaces) {
                File f = new File(ns, name);
                if (f.isDirectory()) return f;
            }
        }
        return null;
    }

    public static World clone(String template, String newName) throws IOException {
        World tw = Bukkit.getWorld(template);
        if (tw != null) tw.save();
        File srcDir = folderOf(template);
        if (srcDir == null) throw new IOException("Template world folder not found: " + template);
        Path src = srcDir.toPath();
        File parent = srcDir.getParentFile() != null ? srcDir.getParentFile() : Bukkit.getWorldContainer();
        Path dst = new File(parent, newName).toPath();
        Files.walkFileTree(src, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                // world "data" holds per-world ids (and nothing a match needs): do not copy it
                if (dir.getParent() != null && dir.getParent().equals(src) && dir.getFileName().toString().equals("data")) return FileVisitResult.SKIP_SUBTREE;
                Files.createDirectories(dst.resolve(src.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                String n = file.getFileName().toString();
                if (n.equals("uid.dat") || n.equals("session.lock") || n.equals("paper-world.yml")) return FileVisitResult.CONTINUE;
                Files.copy(file, dst.resolve(src.relativize(file).toString()), StandardCopyOption.REPLACE_EXISTING);
                return FileVisitResult.CONTINUE;
            }
        });
        World w;
        try {
            w = new WorldCreator(newName).createWorld();
        } catch (Throwable t) {
            Bukkit.getLogger().log(java.util.logging.Level.SEVERE, "[HG] createWorld failed for " + newName + " (copied from " + srcDir + " to " + dst + ")", t);
            throw new IOException("Could not load world " + newName + ": " + t);
        }
        if (w == null) {
            Bukkit.getLogger().severe("[HG] createWorld returned null for " + newName + ". Copied from " + srcDir + " to " + dst + ". Files in copy: " + java.util.Arrays.toString(dst.toFile().list()));
            throw new IOException("Could not load world " + newName + " (see console)");
        }
        w.setAutoSave(false);
        return w;
    }

    public static void delete(World w) {
        if (w == null) return;
        String name = w.getName();
        File dir = w.getWorldFolder();
        Bukkit.unloadWorld(w, false);
        try {
            if (!dir.exists()) return;
            Files.walkFileTree(dir.toPath(), new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                    Files.deleteIfExists(f);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path d, IOException e) throws IOException {
                    Files.deleteIfExists(d);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            Bukkit.getLogger().warning("[HG] Could not delete world " + name + ": " + e.getMessage());
        }
    }
}
