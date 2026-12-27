package visuals;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class App {
    static final String[][] OPTIONS = {
        {"watermark", "Водяной знак"}, {"fps", "FPS"}, {"ping", "Пинг"},
        {"coords", "Координаты"}, {"direction", "Направление"}, {"speed", "Скорость"},
        {"biome", "Биом"}, {"session", "Время сессии"}, {"clock", "Часы"},
        {"armor", "Прочность брони"}, {"effects", "Эффекты"}, {"crosshair", "Свой прицел"},
        {"zoom", "Зум (C)"}, {"trail", "След"}, {"jumpcircle", "Круг при прыжке"},
        {"chinahat", "Шляпа из частиц (вид F5)"}, {"aura", "Аура (вид F5)"},
        {"hitparticles", "Частицы удара"}, {"hitsound", "Звук удара"},
        {"uisound", "Звук переключения"}
    };

    public static void main(String[] args) {
        SwingUtilities.invokeLater(App::open);
    }

    static void open() {
        String appData = System.getenv("APPDATA");
        Path game = appData != null ? Paths.get(appData, ".minecraft")
                : Paths.get(System.getProperty("user.home"), ".minecraft");
        JFrame frame = new JFrame("MyVisuals 26.4.1");
        JTextField folder = new JTextField(game.toString(), 30);
        JPanel grid = new JPanel(new GridLayout(0, 2, 8, 4));
        Map<String, JCheckBox> boxes = new LinkedHashMap<>();
        Properties saved = new Properties();
        try (Reader r = Files.newBufferedReader(game.resolve("config/visuals.properties"))) {
            saved.load(r);
        } catch (IOException ignored) { }
        Runnable save = () -> {
            Properties p = new Properties();
            boxes.forEach((k, b) -> p.setProperty(k, String.valueOf(b.isSelected())));
            try {
                Path dir = Paths.get(folder.getText()).resolve("config");
                Files.createDirectories(dir);
                try (Writer w = Files.newBufferedWriter(dir.resolve("visuals.properties"))) {
                    p.store(w, "MyVisuals");
                }
            } catch (IOException e) {
                JOptionPane.showMessageDialog(frame, "Не удалось сохранить: " + e.getMessage());
            }
        };
        for (String[] o : OPTIONS) {
            JCheckBox box = new JCheckBox(o[1], Boolean.parseBoolean(saved.getProperty(o[0])));
            box.addActionListener(e -> save.run());
            boxes.put(o[0], box);
            grid.add(box);
        }
        JButton install = new JButton("Установить в игру");
        install.addActionListener(e -> {
            try {
                Path self = Paths.get(App.class.getProtectionDomain().getCodeSource()
                        .getLocation().toURI());
                Path mods = Paths.get(folder.getText(), "mods");
                Files.createDirectories(mods);
                Files.copy(self, mods.resolve("MyVisuals.jar"), StandardCopyOption.REPLACE_EXISTING);
                save.run();
                JOptionPane.showMessageDialog(frame, "Готово. Перезапустите Minecraft (Fabric 26.4.1).");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, "Ошибка (закройте игру): " + ex.getMessage());
            }
        });
        JPanel top = new JPanel(new BorderLayout(6, 6));
        top.add(new JLabel("Папка игры:"), BorderLayout.WEST);
        top.add(folder);
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        root.add(top, BorderLayout.NORTH);
        root.add(grid);
        root.add(install, BorderLayout.SOUTH);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.add(root);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
}
