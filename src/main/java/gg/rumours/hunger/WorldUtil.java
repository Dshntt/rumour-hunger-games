package gg.rumours.hunger;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;

/** Copies a template world to a fresh match world and deletes it again afterwards (= automatic map reset). */
public final class WorldUtil {
    private WorldUtil() {}

    public static World clone(String template, String newName) throws IOException {
        Path src = new File(Bukkit.getWorldContainer(), template).toPath();
        Path dst = new File(Bukkit.getWorldContainer(), newName).toPath();
        if (!Files.isDirectory(src)) throw new IOException("Template world folder not found: " + template);
        Files.walkFileTree(src, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(dst.resolve(src.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                String n = file.getFileName().toString();
                if (n.equals("uid.dat") || n.equals("session.lock")) return FileVisitResult.CONTINUE;
                Files.copy(file, dst.resolve(src.relativize(file).toString()), StandardCopyOption.REPLACE_EXISTING);
                return FileVisitResult.CONTINUE;
            }
        });
        World w = new WorldCreator(newName).createWorld();
        if (w == null) throw new IOException("Could not load world " + newName);
        w.setAutoSave(false);
        return w;
    }

    public static void delete(World w) {
        if (w == null) return;
        String name = w.getName();
        Bukkit.unloadWorld(w, false);
        File dir = new File(Bukkit.getWorldContainer(), name);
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
