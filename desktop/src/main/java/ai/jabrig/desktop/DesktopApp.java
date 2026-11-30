package ai.jabrig.desktop;

import ai.jabrig.core.JabrigEngine;
import ai.jabrig.core.connector.Connector;
import ai.jabrig.core.connector.EmailConnector;
import ai.jabrig.core.connector.TelegramConnector;
import ai.jabrig.core.connector.WhatsAppConnector;
import ai.jabrig.core.feedback.FeedbackKind;
import ai.jabrig.core.feedback.FeedbackSystem;
import ai.jabrig.core.identity.IdentityMode;
import ai.jabrig.core.llm.NineRouterProvider;
import ai.jabrig.core.memory.MemoryCache;
import ai.jabrig.core.persona.PersonaProfile;
import ai.jabrig.core.platform.PlatformAdapter;
import ai.jabrig.core.soul.SoulConfiguration;
import ai.jabrig.platform.JvmPlatformAdapter;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

public final class DesktopApp {

    private final JabrigEngine engine;
    private final DesktopUiModel model;
    private final JTextArea output = new JTextArea();
    private final JTextField input = new JTextField(40);
    private final JComboBox<String> modeBox = new JComboBox<>(names(IdentityMode.values()));
    private final JComboBox<String> personaBox = new JComboBox<>(names(PersonaProfile.values()));
    private final JComboBox<String> connectorBox = new JComboBox<>();
    private final JTextField targetField = new JTextField(14);
    private final JTextField connectorText = new JTextField(20);

    public DesktopApp(JabrigEngine engine, PlatformAdapter adapter, List<Connector> connectors) {
        this.engine = engine;
        this.model = new DesktopUiModel(engine, adapter, connectors);
        for (Connector connector : connectors) {
            connectorBox.addItem(connector.id());
        }
        if (connectorBox.getItemCount() == 0) {
            connectorBox.addItem("telegram");
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JabrigEngine engine = new JabrigEngine(
                    NineRouterProvider.fromEnvironment(),
                    new SoulConfiguration(), new FeedbackSystem(),
                    new MemoryCache(500, Duration.ofHours(1)));
            List<Connector> connectors = List.of(
                    TelegramConnector.fromEnvironment(),
                    EmailConnector.fromEnvironment(),
                    WhatsAppConnector.fromEnvironment());
            new DesktopApp(engine, new JvmPlatformAdapter(), connectors).showFrame();
        });
    }

    public void showFrame() {
        JFrame frame = new JFrame("Jabrig AI");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLayout(new BorderLayout(6, 6));

        output.setEditable(false);
        output.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        output.setLineWrap(true);
        output.setWrapStyleWord(true);
        frame.add(new JScrollPane(output), BorderLayout.CENTER);

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Mode"));
        top.add(modeBox);
        top.add(new JLabel("Persona"));
        top.add(personaBox);
        top.add(button("Kirim Mode", () -> runAsync(() -> model.setModeAndSubmit(
                input.getText(), (String) modeBox.getSelectedItem()))));
        top.add(button("Kirim Persona", () -> runAsync(() -> model.setPersonaAndSubmit(
                input.getText(), (String) personaBox.getSelectedItem()))));
        frame.add(top, BorderLayout.NORTH);

        JPanel middle = new JPanel(new FlowLayout(FlowLayout.LEFT));
        middle.add(button("Bicara", model::speakLast));
        middle.add(button("Dengar", () -> runAsync(model::listenAndSubmit)));
        middle.add(button("Baca Pesan", () -> runAsync(model::readMessages)));
        middle.add(button("Foto", () -> {
            String path = JOptionPane.showInputDialog(frame, "Path foto:");
            String caption = input.getText();
            runAsync(() -> model.photo(path, caption));
        }));
        for (FeedbackKind kind : FeedbackKind.values()) {
            middle.add(button(kind.emoji, () -> model.feedback(kind)));
        }
        frame.add(middle, BorderLayout.WEST);

        JPanel volume = new JPanel(new FlowLayout(FlowLayout.LEFT));
        volume.add(new JLabel("Volume"));
        for (String action : List.of("naik", "turun", "mute", "unmute", "50")) {
            volume.add(button(action, () -> append(model.volume(action))));
        }
        frame.add(volume, BorderLayout.SOUTH);

        JPanel connectorPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        connectorPanel.add(new JLabel("Konektor"));
        connectorPanel.add(connectorBox);
        connectorPanel.add(targetField);
        connectorPanel.add(connectorText);
        connectorPanel.add(button("Kirim Connector", () -> runAsync(() -> model.connector(
                (String) connectorBox.getSelectedItem(),
                targetField.getText(), connectorText.getText()))));
        frame.add(connectorPanel, BorderLayout.EAST);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(input, BorderLayout.CENTER);
        bottom.add(button("Kirim", () -> runAsync(() -> model.submit(input.getText()))), BorderLayout.EAST);
        frame.add(bottom, BorderLayout.PAGE_END);

        frame.setSize(880, 620);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private JButton button(String label, Runnable action) {
        JButton button = new JButton(label);
        button.addActionListener(e -> {
            try {
                action.run();
            } catch (RuntimeException ex) {
                append("Error: " + ex.getMessage());
            }
        });
        return button;
    }

    private void append(String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        output.append(text);
        output.append("\n");
        output.setCaretPosition(output.getDocument().getLength());
    }

    private void runAsync(Supplier<String> supplier) {
        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() {
                return supplier.get();
            }

            @Override
            protected void done() {
                try {
                    append(get());
                } catch (Exception e) {
                    append("Error: " + e.getMessage());
                }
            }
        };
        worker.execute();
    }

    private static String[] names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toArray(String[]::new);
    }
}
