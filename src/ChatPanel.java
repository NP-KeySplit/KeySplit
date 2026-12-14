import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class ChatPanel extends JPanel {
    private final JTextArea chatArea = new JTextArea();
    private final JTextField chatInput = new JTextField();
    private final JButton chatSendButton = new JButton("전송");

    private final BooleanSupplier canChat;
    private final BooleanSupplier connected;
    private final Consumer<String> send;

    ChatPanel(BooleanSupplier canChat, BooleanSupplier connected, Consumer<String> send) {
        super(new BorderLayout(6, 6));
        this.canChat = canChat;
        this.connected = connected;
        this.send = send;
        Font chatFont = new Font("Malgun Gothic", Font.PLAIN, 13);
        chatArea.setFont(chatFont);
        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        add(new JScrollPane(chatArea), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        JLabel guide = new JLabel("귓속말: /to 닉네임 내용");
        guide.setFont(chatFont.deriveFont(11f));
        bottom.add(guide, BorderLayout.NORTH);
        JPanel inputPanel = new JPanel(new BorderLayout(6, 0));
        chatInput.setFont(chatFont);
        chatInput.setToolTipText("전체 채팅 또는 /to 닉네임 내용 (내용 1~200자)");
        inputPanel.add(chatInput, BorderLayout.CENTER);
        chatSendButton.setFocusable(false);
        inputPanel.add(chatSendButton, BorderLayout.EAST);
        bottom.add(inputPanel, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        styleChat(this);

        ChatAction action = new ChatAction();
        chatSendButton.addActionListener(action);
        chatInput.addActionListener(action);
    }

    private void styleChat(Component component) {
        Color background = new Color(250, 238, 208);
        Color foreground = new Color(78, 43, 25);
        component.setBackground(background);
        component.setForeground(foreground);
        if (component instanceof JTextComponent) {
            ((JTextComponent) component).setCaretColor(foreground);
        }
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) styleChat(child);
        }
    }

    private class ChatAction implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            if (!canChat.getAsBoolean()) return;
            String text = chatInput.getText();
            if (text.contains("\n") || text.contains("\r")) {
                appendChat("[시스템] 채팅은 한 줄로 입력해 주세요.");
                return;
            }
            text = text.trim();
            if (text.isEmpty()) return;

            if (text.equals("/to") || text.startsWith("/to ")) {
                // 귓속말 대상과 본문 길이는 서버에서 검사함
                send.accept(text);
            } else {
                if (text.length() > 200) {
                    appendChat("[시스템] 채팅은 1~200자로 입력해 주세요.");
                    return;
                }
                send.accept("/chat " + text);
            }
            // 내 메시지도 서버에서 수신했을 때만 출력하여 중복 표시 방지함
            if (connected.getAsBoolean()) chatInput.setText("");
            chatInput.requestFocusInWindow();
        }
    }

    // 화면 갱신 스레드에서 채팅을 출력하고 마지막 메시지로 스크롤함
    void appendChat(String message) {
        chatArea.append(message + "\n");
        scrollToEnd();
    }

    void scrollToEnd() {
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    void focusInput() {
        chatInput.requestFocusInWindow();
    }

    void setChatEnabled(boolean enabled) {
        chatInput.setEnabled(enabled);
        chatSendButton.setEnabled(enabled);
    }
}
