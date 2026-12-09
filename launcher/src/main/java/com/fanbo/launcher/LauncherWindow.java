package com.fanbo.launcher;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Male okno ze stanem kazdego elementu. Zamkniecie okna = zatrzymanie calej aplikacji. */
public class LauncherWindow implements Launcher.Listener {

    private static final Color ACCENT = new Color(0x1f6f54);
    private static final Color MUTED = new Color(0x8e8b84);
    private static final Color AMBER = new Color(0xd09a1e);
    private static final Color RED = new Color(0xb42318);

    private final JFrame frame = new JFrame("passwd");
    private final JLabel headline = new JLabel("Uruchamianie…");
    private final JLabel subline = new JLabel("To może chwilę potrwać.");
    private final Map<String, JLabel[]> rows = new LinkedHashMap<>();
    private final JButton openApp = new JButton("Otwórz aplikację");
    private final JButton openMail = new JButton("Skrzynka OTP");
    private final JButton openLogs = new JButton("Logi");

    private Launcher launcher;
    private Thread startThread;
    private boolean closing;

    public void start(Launcher launcher) {
        this.launcher = launcher;
        buildUi();
        frame.setVisible(true);

        startThread = new Thread(() -> {
            try {
                launcher.start();
                SwingUtilities.invokeLater(this::showReady);
            } catch (LauncherException e) {
                if (!closing) {
                    SwingUtilities.invokeLater(() -> showError(e.getMessage()));
                }
            }
        }, "launcher-start");
        startThread.start();
    }

    @Override
    public void onStep(String step, Launcher.State state, String detail) {
        SwingUtilities.invokeLater(() -> {
            JLabel[] row = rows.get(step);
            if (row == null) return;
            row[0].setForeground(switch (state) {
                case WAITING -> MUTED;
                case STARTING -> AMBER;
                case RUNNING -> ACCENT;
                case FAILED -> RED;
            });
            //pelny opis bledu idzie do naglowka (showError), w wierszu tylko krotko - dlugi tekst rozjezdzal okno
            row[2].setText(state == Launcher.State.FAILED ? "Błąd" : detail);
            row[2].setToolTipText(detail);
            if (step.equals(Launcher.STEP_CONTAINERS) && state == Launcher.State.RUNNING) {
                openMail.setEnabled(true);
            }
        });
    }

    private void showReady() {
        headline.setText("Aplikacja działa");
        subline.setText(Launcher.APP_URL + "  ·  zamknięcie okna zatrzyma wszystko");
        openApp.setEnabled(true);
        frame.getRootPane().setDefaultButton(openApp);
        browse(Launcher.APP_URL);
    }

    private void showError(String message) {
        headline.setText("Nie udało się uruchomić");
        //staly rozmiar w <div>, zeby dlugi komunikat zawijal sie w linie, a nie rozpychal okna
        subline.setText("<html><div style='width:360px'>" + message + "</div></html>");
        frame.pack();
    }

    private void buildUi() {
        frame.setIconImages(List.of(logo(16), logo(32), logo(64)));
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                shutdown();
            }
        });

        JPanel root = new JPanel(new BorderLayout(0, 18));
        root.setBorder(new EmptyBorder(20, 22, 18, 22));

        // naglowek: logo + stan
        JPanel header = new JPanel(new BorderLayout(14, 0));
        header.add(new JLabel(new ImageIcon(logo(40))), BorderLayout.WEST);
        JPanel texts = new JPanel();
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        headline.setFont(headline.getFont().deriveFont(Font.BOLD, 16f));
        subline.setForeground(MUTED);
        texts.add(headline);
        texts.add(subline);
        header.add(texts, BorderLayout.CENTER);
        root.add(header, BorderLayout.NORTH);

        // wiersze ze stanem
        JPanel list = new JPanel(new GridBagLayout());
        addRow(list, Launcher.STEP_DOCKER, "Docker");
        addRow(list, Launcher.STEP_CONTAINERS, "Baza i kolejka");
        for (Launcher.Service service : Launcher.SERVICES) {
            addRow(list, service.name(), service.name());
        }
        root.add(list, BorderLayout.CENTER);

        // przyciski
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        openLogs.addActionListener(e -> openFolder(launcher.logsDir()));
        openMail.addActionListener(e -> browse(Launcher.MAILDEV_URL));
        openApp.addActionListener(e -> browse(Launcher.APP_URL));
        openMail.setEnabled(false);
        openApp.setEnabled(false);
        buttons.add(openLogs);
        buttons.add(openMail);
        buttons.add(openApp);
        root.add(buttons, BorderLayout.SOUTH);

        frame.setContentPane(root);
        frame.setMinimumSize(new Dimension(500, 0));
        frame.pack();
        frame.setResizable(false);
        frame.setLocationRelativeTo(null);
    }

    private void addRow(JPanel list, String step, String label) {
        JLabel dot = new JLabel("●");
        dot.setForeground(MUTED);
        JLabel name = new JLabel(label);
        JLabel detail = new JLabel("Oczekuje");
        detail.setForeground(MUTED);
        detail.setHorizontalAlignment(SwingConstants.RIGHT);
        detail.setPreferredSize(new Dimension(300, detail.getPreferredSize().height));

        GridBagConstraints c = new GridBagConstraints();
        c.gridy = rows.size();
        c.insets = new Insets(4, 0, 4, 10);
        c.anchor = GridBagConstraints.WEST;
        list.add(dot, c);
        c.weightx = 1;
        list.add(name, c);
        c.weightx = 0;
        c.insets = new Insets(4, 0, 4, 0);
        c.anchor = GridBagConstraints.EAST;
        list.add(detail, c);

        rows.put(step, new JLabel[]{dot, name, detail});
    }

    private void shutdown() {
        if (closing) return;
        closing = true;
        headline.setText("Zatrzymywanie…");
        subline.setText("Wyłączam serwisy i kontenery.");
        openApp.setEnabled(false);
        openMail.setEnabled(false);

        new Thread(() -> {
            startThread.interrupt();
            launcher.stop();
            System.exit(0);
        }, "launcher-stop").start();
    }

    private void browse(String url) {
        try {
            Desktop.getDesktop().browse(URI.create(url));
        } catch (IOException | UnsupportedOperationException e) {
            JOptionPane.showMessageDialog(frame, "Otwórz w przeglądarce: " + url);
        }
    }

    private void openFolder(Path folder) {
        try {
            Desktop.getDesktop().open(folder.toFile());
        } catch (IOException | UnsupportedOperationException | IllegalArgumentException e) {
            JOptionPane.showMessageDialog(frame, folder.toString());
        }
    }

    // to samo logo co we frontendzie (zielony kwadrat z dziurka od klucza)
    static BufferedImage logo(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(size / 24.0, size / 24.0);
        g.setColor(ACCENT);
        g.fill(new RoundRectangle2D.Double(0, 0, 24, 24, 12, 12));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(8.8, 6.8, 6.4, 6.4));
        Path2D stem = new Path2D.Double();
        stem.moveTo(10.5, 11.5);
        stem.lineTo(13.5, 11.5);
        stem.lineTo(14.4, 18);
        stem.lineTo(9.6, 18);
        stem.closePath();
        g.fill(stem);
        g.dispose();
        return image;
    }
}
