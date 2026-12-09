package com.fanbo.launcher;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class LauncherApp {

    public static void main(String[] args) throws IOException {
        // pomocniczo przy budowaniu: generuje ikonke .ico dla jpackage z tego samego rysunku co okno
        if (args.length == 2 && args[0].equals("--export-icon")) {
            writeIco(Path.of(args[1]), 16, 32, 48, 256);
            return;
        }

        Path appHome = detectAppHome();
        Path dataDir = Path.of(System.getProperty("user.home"), ".passwd-manager");

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (ReflectiveOperationException | UnsupportedLookAndFeelException ignored) {
                // zostaje domyslny wyglad Swinga
            }
            LauncherWindow window = new LauncherWindow();
            window.start(new Launcher(appHome, dataDir, window));
        });
    }

    // plik .ico = naglowek + katalog obrazkow + obrazki PNG (Windows Vista+ czyta PNG w srodku .ico)
    private static void writeIco(Path file, int... sizes) throws IOException {
        List<byte[]> images = new ArrayList<>();
        for (int size : sizes) {
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(LauncherWindow.logo(size), "png", png);
            images.add(png.toByteArray());
        }

        int headerSize = 6 + 16 * sizes.length;
        ByteBuffer buffer = ByteBuffer.allocate(headerSize + images.stream().mapToInt(i -> i.length).sum())
                .order(ByteOrder.LITTLE_ENDIAN);
        buffer.putShort((short) 0).putShort((short) 1).putShort((short) sizes.length);
        int offset = headerSize;
        for (int i = 0; i < sizes.length; i++) {
            int size = sizes[i] >= 256 ? 0 : sizes[i]; // 0 oznacza 256
            buffer.put((byte) size).put((byte) size).put((byte) 0).put((byte) 0)
                    .putShort((short) 1).putShort((short) 32)
                    .putInt(images.get(i).length).putInt(offset);
            offset += images.get(i).length;
        }
        images.forEach(buffer::put);
        Files.write(file, buffer.array());
    }

    // folder, w ktorym leza services\ i docker\ (obok PasswdManager.exe)
    private static Path detectAppHome() {
        String override = System.getProperty("passwd.home");
        if (override != null) {
            return Path.of(override).toAbsolutePath();
        }
        String exe = System.getProperty("jpackage.app-path");
        if (exe != null) {
            return Path.of(exe).toAbsolutePath().getParent();
        }
        return Path.of("").toAbsolutePath();
    }
}
