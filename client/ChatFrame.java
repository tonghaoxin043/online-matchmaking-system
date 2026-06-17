package client;

import model.Message;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 线上婚恋交友系统 - 实时聊天窗口界面 (Swing GUI)
 * * 功能描述：
 * 当用户在主界面点击某位好友聊天时，会弹起此窗口。
 * 支持在文本框输入消息发送、自动滚动更新聊天内容，并对“自己”和“好友”的消息进行不同的颜色样式渲染。
 */
public class ChatFrame extends JFrame {
    // ---- 核心网络与业务属性 ----
    private ClientSocket clientSocket; // 客户端网络套接字引用，用于发送消息给服务器
    private int myUserId;              // 当前登录用户的ID（我）
    private String myNickname;         // 当前登录用户的昵称（我）
    private int friendId;              // 正在聊天的好友的ID
    private String friendName;         // 正在聊天的好友的昵称

    // ---- UI 界面组件 ----
    private JTextPane chatPane;        // 多样式文本面板，用于显示图文或不同颜色的聊天记录（比 JTextArea 更强大）
    private JTextField inputField;     // 单行文本输入框，用户在此输入聊天内容
    private JButton sendButton;        // “发送”按钮
    private StyledDocument doc;        // 关联到 chatPane 的富文本模型，通过它插入不同样式的文字
    private List<String> chatRecords = new ArrayList<>(); // 内存中备份的纯文本聊天记录列表

    // 静态常量：定义时间格式，只显示时分秒（例如 14:30:05）
    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("HH:mm:ss");

    /**
     * 聊天窗口构造函数
     * @param clientSocket 网络通信套接字
     * @param myUserId 当前用户ID
     * @param myNickname 当前用户昵称
     * @param friendId 好友ID
     * @param friendName 好友昵称
     */
    public ChatFrame(ClientSocket clientSocket, int myUserId, String myNickname,
                     int friendId, String friendName) {
        this.clientSocket = clientSocket;
        this.myUserId = myUserId;
        this.myNickname = myNickname;
        this.friendId = friendId;
        this.friendName = friendName;

        // 设置窗口标题（显示正在和谁聊天）
        setTitle("与 " + friendName + " 聊天中");
        // 设置窗口大小（宽500像素，高450像素）
        setSize(500, 450);
        // 设置窗口居中显示
        setLocationRelativeTo(null);
        // 设置关闭模式：只销毁当前窗口（DISPOSE），而不退出整个应用程序（EXIT）
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        // 初始化图形界面布局与组件
        initUI();
    }

    /**
     * 初始化界面组件与事件绑定
     */
    private void initUI() {
        // 1. 创建聊天显示区域
        chatPane = new JTextPane();
        chatPane.setEditable(false); // 设置为不可编辑，防止用户直接在聊天记录里打字修改
        chatPane.setBackground(new Color(255, 248, 250)); // 设置温馨的淡粉/淡白色背景
        doc = chatPane.getStyledDocument(); // 获取富文本的操作文档对象

        // 获取全局的样式上下文（用于后续创建各种字体、颜色样式）
        StyleContext sc = StyleContext.getDefaultStyleContext();

        // 将聊天面板放入滚动面板（JScrollPane）中，当聊天记录超出窗口高度时会自动出现滚动条
        JScrollPane scrollPane = new JScrollPane(chatPane);
        // 为滚动面板设置一个粉红色的线形边框，并带上“聊天记录”的标题
        scrollPane.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(220, 50, 100)), "聊天记录"));

        // 2. 创建底部输入区域面板（采用边界布局 BorderLayout，组件间距横向5像素，纵向0）
        JPanel inputPanel = new JPanel(new BorderLayout(5, 0));
        inputPanel.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5)); // 设置四周内边距（留白）
        inputPanel.setBackground(new Color(255, 240, 245)); // 淡粉色背景

        // 创建输入框并设置字体样式
        inputField = new JTextField();
        inputField.setFont(new Font("微软雅黑", Font.PLAIN, 14));

        // 创建放置发送按钮的小面板，使用右对齐的流式布局（FlowLayout）
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        buttonPanel.setBackground(new Color(255, 240, 245));

        // 创建“发送”按钮并定制主题色
        sendButton = new JButton("发送");
        sendButton.setFont(new Font("微软雅黑", Font.BOLD, 14));
        sendButton.setBackground(new Color(220, 50, 100)); // 浪漫的粉红/深红主色调
        sendButton.setForeground(Color.WHITE);             // 字体设为白色
        sendButton.setFocusPainted(false);                 // 移除点击时的虚线焦点边框

        // 将发送按钮加入到按钮小面板
        buttonPanel.add(sendButton);

        // 组装输入区域：输入框占满中间（CENTER），按钮面板靠右放置（EAST）
        inputPanel.add(inputField, BorderLayout.CENTER);
        inputPanel.add(buttonPanel, BorderLayout.EAST);

        // 3. 将各大主面板添加到 JFrame 窗口中
        add(scrollPane, BorderLayout.CENTER); // 聊天记录放在中间，占据主要面积
        add(inputPanel, BorderLayout.SOUTH);  // 输入栏放在最底部

        // 4. 事件监听器绑定
        // 点击“发送”按钮时触发发送
        sendButton.addActionListener(e -> sendMessage());
        // 在文本输入框中直接敲“回车键（Enter）”时，也能触发发送
        inputField.addActionListener(e -> sendMessage());
    }

    /**
     * 读取输入框内容，并封装成消息包发送出去
     */
    private void sendMessage() {
        String text = inputField.getText().trim(); // 获取用户输入的文本并去除首尾空格
        if (text.isEmpty()) return; // 如果内容为空，直接拦截，不做任何操作

        // 实例化一个消息对象（消息类型为聊天通信，填入我的ID、好友的ID、聊天内容）
        Message msg = new Message(Message.PROTO_CHAT, myUserId, friendId, text);
        // 通过 Socket 管道将消息序列化发送给服务器，再由服务器转发给对应的好友
        clientSocket.sendMessage(msg);

        // 将自己发送的话立刻显示在本地的聊天窗口上
        appendMessage("我", text, true);

        // 清空输入框，方便下一次输入
        inputField.setText("");
    }

    /**
     * 接收服务器转发过来的好友消息（由客户端后台的网络监听线程收到消息后，跨线程调用此方法）
     * @param fromName 发送人的昵称
     * @param content 消息内容
     */
    public void receiveMessage(String fromName, String content) {
        // 调用内部方法追加到聊天面板，标记 isSelf 为 false（表示是别人发的）
        appendMessage(fromName, content, false);
    }

    /**
     * 将消息进行精细化格式排版，并追加渲染到富文本面板上
     * @param sender 发送者名字
     * @param content 消息正文
     * @param isSelf 是否是自己发送的消息
     */
    private void appendMessage(String sender, String content, boolean isSelf) {
        try {
            String timestamp = LocalDateTime.now().format(DTF); // 获取当前时间戳字符串
            String record = "[" + timestamp + "] " + sender + ": " + content;
            chatRecords.add(record); // 保存到纯文本历史队列

            StyleContext sc = StyleContext.getDefaultStyleContext();

            // --- 1. 样式化插入时间戳 ---
            Style timeStyle = sc.addStyle("time", null);
            timeStyle.addAttribute(StyleConstants.FontSize, 11);     // 字号 11
            timeStyle.addAttribute(StyleConstants.Foreground, Color.GRAY); // 灰色字体
            // 插入到文档末尾 (doc.getLength())，内容形如 "[12:30:15]\n"
            doc.insertString(doc.getLength(), "[" + timestamp + "]\n", timeStyle);

            // --- 2. 样式化插入发送者姓名 ---
            Style senderStyle = sc.addStyle("sender", null);
            senderStyle.addAttribute(StyleConstants.FontSize, 13);    // 字号 13
            senderStyle.addAttribute(StyleConstants.Bold, true);       // 加粗
            // 区分颜色：如果是自己发的，显示深绿色；如果是对方发的，显示系统主题粉红色
            senderStyle.addAttribute(StyleConstants.Foreground,
                    isSelf ? new Color(0, 100, 0) : new Color(220, 50, 100));
            // 插入形如 "我: " 或 "小美: "
            doc.insertString(doc.getLength(), sender + ": ", senderStyle);

            // --- 3. 样式化插入聊天正文 ---
            Style contentStyle = sc.addStyle("content", null);
            contentStyle.addAttribute(StyleConstants.FontSize, 14);    // 正文字体稍大（14号）
            contentStyle.addAttribute(StyleConstants.Foreground, Color.BLACK); // 黑色文字
            // 插入内容并在末尾加两个换行，与下一条消息拉开间距
            doc.insertString(doc.getLength(), content + "\n\n", contentStyle);

            // --- 4. 自动滚动 ---
            // 将文本光标移动到当前文档的最末尾，强制让 JScrollPane 自动向下滚动到最新消息处
            chatPane.setCaretPosition(doc.getLength());
        } catch (BadLocationException e) {
            // 如果在非法的文本位置插入数据，捕获异常并打印
            e.printStackTrace();
        }
    }
}