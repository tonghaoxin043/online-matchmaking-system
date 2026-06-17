package client;

import model.Message;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 线上婚恋交友系统 - 客户端系统主界面大厅 (Swing GUI)
 * * 功能描述：
 * 该类是系统最核心的窗口视图，采用卡片式多标签页承载所有主业务。
 * 具备维护当前用户的 Session 状态、统一监听并分发服务器网络包、集中管理所有好友聊天子窗口（防止重复弹窗）等职责。
 */
public class MainFrame extends JFrame {
    // ---- 后台依赖与全局 Session 凭证 ----
    private ClientSocket clientSocket; // 全局 Socket 通信管道句柄
    private int userId;                // 当前登录用户的唯一主键 ID
    private String userNickname;       // 当前登录用户的昵称

    // ---- 顶层视窗组件 ----
    private JTabbedPane tabbedPane;    // 多标签页容器面板，负责切换不同的功能大卡片
    private JPanel onlineUserPanel;    // 实时在线用户列表容器
    private JLabel nicknameLabel;      // 顶部欢迎栏的用户昵称标签

    // ---- 内存状态机与视窗映射缓存（高并发与防重复弹窗设计） ----
    // 缓存“昵称 (用户名)”到“用户ID”的映射，方便通过界面文本反查 ID
    private Map<String, Integer> userNameMap = new HashMap<>();
    // 核心设计：存储所有已经弹出的子聊天视窗映射，[好友ID -> 聊天窗口实例]。用于实现“若窗口已存在则直接推到最前，否则才新建窗口”的防止重复弹窗逻辑。
    private Map<Integer, ChatFrame> chatFrames = new HashMap<>();

    // ---- 各大子功能面板的强引用句柄 ----
    private JPanel searchResultPanel;  // 用户名/城市模糊搜索的结果容器面板
    private PostFeedPanel postFeedPanel; // 恋爱动态朋友圈广场面板
    private FilterPanel filterPanel;     // 精细化多条件红娘筛选面板

    /**
     * 主界面构造函数
     * @param clientSocket 网络套接字
     * @param userId 登录成功的用户ID
     * @param nickname 登录成功的用户昵称
     */
    public MainFrame(ClientSocket clientSocket, int userId, String nickname) {
        this.clientSocket = clientSocket;
        this.userId = userId;
        this.userNickname = nickname;

        // 设置主窗口基础参数
        setTitle("线上婚恋交友系统 - 欢迎 " + nickname);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); // 点击关闭按钮时，直接彻底杀掉 Java 进程退出系统
        setSize(800, 600); // 设定大厅黄金视窗尺寸：宽 800 像素，高 600 像素
        setLocationRelativeTo(null); // 窗口在屏幕绝对居中

        initUI();               // 手工编排并组装大厅的复杂的树状布局结构
        setupMessageListener(); // 劫持并重写 Socket 的观察者监听器，让主窗口接管全局网络包分发
        loadInitialData();      // 触发展示层初始化：启动时自动向服务器申请一波最新的在线用户名单
    }

    /**
     * 编排大厅视图层次
     */
    private void initUI() {
        // ==================== 1. 构建顶部欢迎栏面板 (NORTH) ====================
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.setBackground(new Color(255, 230, 238)); // 极其柔和的淡粉色背景
        topPanel.setBorder(BorderFactory.createEmptyBorder(10, 15, 10, 15)); // 四周内留白边距

        JLabel welcomeLabel = new JLabel("线上婚恋交友系统");
        welcomeLabel.setFont(new Font("微软雅黑", Font.BOLD, 20));
        welcomeLabel.setForeground(new Color(220, 50, 100)); // 婚恋玫瑰红

        // 会话状态展示
        nicknameLabel = new JLabel("当前用户: " + userNickname);
        nicknameLabel.setFont(new Font("微软雅黑", Font.PLAIN, 14));
        nicknameLabel.setForeground(new Color(100, 100, 100));

        // 功能大按钮：个人详细档案查阅
        JButton profileBtn = new JButton("个人资料");
        styleButton(profileBtn); // 注入系统按钮统一皮肤样式
        profileBtn.addActionListener(e -> {
            // 向服务器发起获取个人完整原始资料（如身高、学历、薪资、定居状态）的请求包
            Message msg = new Message(Message.PROTO_GET_PROFILE, userId, 0, "");
            clientSocket.sendMessage(msg);
        });

        // 功能大按钮：安全注销并断开链路
        JButton logoutButton = new JButton("退出登录");
        logoutButton.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        logoutButton.setBackground(new Color(220, 50, 100));
        logoutButton.setForeground(Color.WHITE);
        logoutButton.setFocusPainted(false);
        logoutButton.setOpaque(true);
        logoutButton.setContentAreaFilled(true);
        logoutButton.setBorderPainted(false);
        logoutButton.addActionListener(e -> doLogout());

        // 将右侧的个人会话状态、修改资料按钮、注销按钮合并放入一个小右置流面板中
        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        rightPanel.setBackground(new Color(255, 230, 238)); // 保持底色融洽
        rightPanel.add(nicknameLabel);
        rightPanel.add(profileBtn);
        rightPanel.add(logoutButton);

        // 组装顶部工具栏：标题靠左（WEST），操作按钮集群靠右（EAST）
        topPanel.add(welcomeLabel, BorderLayout.WEST);
        topPanel.add(rightPanel, BorderLayout.EAST);

        // ==================== 2. 构建中央功能选项卡组合 (CENTER) ====================
        tabbedPane = new JTabbedPane();
        tabbedPane.setFont(new Font("微软雅黑", Font.PLAIN, 14));

        // 依次将各大主业务子卡片注入标签容器中
        tabbedPane.addTab("在线用户", createOnlineUsersPanel());
        tabbedPane.addTab("条件筛选", createFilterPanel());
        tabbedPane.addTab("搜索用户", createSearchPanel());
        tabbedPane.addTab("动态广场", createPostFeedPanel());
        tabbedPane.addTab("数据导出", createFilePanel());

        // 界面合体拼装
        add(topPanel, BorderLayout.NORTH);   // 工具条贴在最上端
        add(tabbedPane, BorderLayout.CENTER); // 核心标签选项卡占满全屏中央

        // 特效优化：为卡片切换动作绑定事件驱动监听器
        tabbedPane.addChangeListener(e -> {
            int selectedIndex = tabbedPane.getSelectedIndex(); // 捕获用户手滑切换到了第几个页签
            String title = tabbedPane.getTitleAt(selectedIndex); // 拿到选中的标签文本名字

            // 当用户点击“动态广场”这一页时，无需用户手动刷新，程序立即自动触发网络向服务器拉取最新一页的朋友圈相亲动态
            if ("动态广场".equals(title) && postFeedPanel != null) {
                postFeedPanel.refreshPosts();
            }
        });
    }

    /**
     * 【子卡片工厂一】：创建“在线用户列表”功能面板
     */
    private JPanel createOnlineUsersPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(255, 248, 250));

        // 列表核心承载盘
        onlineUserPanel = new JPanel();
        onlineUserPanel.setLayout(new BoxLayout(onlineUserPanel, BoxLayout.Y_AXIS)); // 按 Y 轴纵向依次罗列名片
        onlineUserPanel.setBackground(new Color(255, 248, 250));

        // 套入带有垂直滚动条的外壳，边框线为粉色，带上“在线用户列表”的大标题
        JScrollPane scrollPane = new JScrollPane(onlineUserPanel);
        scrollPane.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(220, 50, 100)), "在线用户列表"));

        JButton refreshBtn = new JButton("刷新");
        styleButton(refreshBtn);
        refreshBtn.addActionListener(e -> requestOnlineUsers()); // 点击后向服务器重发在线索取请求

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT)); // 刷新按钮右对齐
        topPanel.setBackground(new Color(255, 248, 250));
        topPanel.add(refreshBtn);

        panel.add(topPanel, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    /**
     * 【子卡片工厂二】：创建“模糊搜索用户”功能面板
     */
    private JPanel createSearchPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(255, 248, 250));

        // 顶部的条件输入栏
        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 15));
        searchPanel.setBackground(new Color(255, 248, 250));

        JTextField searchField = new JTextField(20); // 搜索关键词长文本输入框
        searchField.setFont(new Font("微软雅黑", Font.PLAIN, 14));

        JButton searchBtn = new JButton("搜索");
        styleButton(searchBtn);

        searchPanel.add(new JLabel("请输入用户名/昵称/城市:"));
        searchPanel.add(searchField);
        searchPanel.add(searchBtn);

        // 下方的搜索结果陈列容器
        searchResultPanel = new JPanel();
        searchResultPanel.setLayout(new BoxLayout(searchResultPanel, BoxLayout.Y_AXIS)); // 垂直卡片流
        searchResultPanel.setBackground(new Color(255, 248, 250));
        JScrollPane resultScroll = new JScrollPane(searchResultPanel);
        resultScroll.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(220, 50, 100)), "搜索结果"));

        // 绑定动作：向服务器索取模糊搜索匹配的用户串数据
        searchBtn.addActionListener(e -> {
            String keyword = searchField.getText().trim();
            if (!keyword.isEmpty()) {
                Message searchMsg = new Message(Message.PROTO_SEARCH_USER, userId, 0, keyword);
                clientSocket.sendMessage(searchMsg);
            }
        });

        panel.add(searchPanel, BorderLayout.NORTH);
        panel.add(resultScroll, BorderLayout.CENTER);
        return panel;
    }

    /**
     * 【子卡片工厂三】：创建“数据备份与导出”功能面板
     */
    private JPanel createFilePanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(255, 248, 250));

        JButton exportBtn = new JButton("导出用户数据到文件");
        styleButton(exportBtn);
        exportBtn.setPreferredSize(new Dimension(280, 50));

        // 极简事件：点击直接把当前的 Session 简要信息发给服务端处理
        exportBtn.addActionListener(e -> {
            String info = "User_ID: " + userId + "\nNickname: " + userNickname + "\nExport_Time: " + LocalDateTime.now();
            clientSocket.sendMessage(new Message(Message.PROTO_SAVE_FILE, userId, 0, info));
        });

        panel.add(exportBtn, new GridBagConstraints());
        return panel;
    }

    /**
     * 辅助工厂：快速将普通的 JButton 渲染为交友系统统一的高颜值扁平化粉红按钮皮肤
     */
    private void styleButton(JButton btn) {
        btn.setFont(new Font("微软雅黑", Font.BOLD, 13));
        btn.setBackground(new Color(220, 50, 100));
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setBorderPainted(false);
    }

    /**
     * 核心网络事件劫持：重写网络消息回调接口，全权托管后续行为
     */
    private void setupMessageListener() {
        clientSocket.setMessageListener(new ClientSocket.MessageListener() {
            @Override
            public void onMessageReceived(Message msg) {
                //Socket 接收线程收到长连接数据包后，强制派发给主 Swing 的事件分发线程（EDT）安全异步更新 UI
                SwingUtilities.invokeLater(() -> handleServerMessage(msg));
            }

            @Override
            public void onConnectionStatus(boolean connected, String message) {
                // 如果发现连线在半路断开（可能服务端关闭或网线被拔掉）
                if (!connected) {
                    SwingUtilities.invokeLater(() -> {
                        JOptionPane.showMessageDialog(MainFrame.this, message, "连接断开", JOptionPane.ERROR_MESSAGE);
                        new LoginFrame().setVisible(true); // 唤起最初的登录界面方便重连
                        dispose(); // 彻底自我销毁、抹除当前大厅的一切内存痕迹
                    });
                }
            }
        });
    }

    /**
     * 核心路由中枢（核心分发器）：根据收到的网络包协议类型（getProtocol()），精确分流控制逻辑
     * @param msg 来自网络反序列化上来的最新 Message 通信数据包
     */
    private void handleServerMessage(Message msg) {
        switch (msg.getProtocol()) {

            // 收到的是在线用户列表数据流
            case Message.PROTO_ONLINE_USERS:
                updateOnlineUsers(msg.getContent());
                break;

            // 收到的是模糊搜索返回的用户集合串
            case Message.PROTO_USER_LIST:
                updateSearchResults(msg.getContent());
                break;

            // 长连接收到了一条好友私聊消息！
            case Message.PROTO_CHAT:
                // 优先看消息里带没带明文发送者名字，若没带则去本地内存库查映射反推名字
                String fromName = msg.getFromUsername() != null ? msg.getFromUsername() :
                        getUsernameFromId(msg.getFromUserId());

                // 1. 去 chatFrames 视窗缓存映射中检查：我当前到底有没有和这个人建立聊天窗口？
                ChatFrame cf = chatFrames.get(msg.getFromUserId());
                if (cf != null && cf.isVisible()) {
                    // 2. 窗口不仅存在且正好浮在台前：直接将消息文字注入到那个窗口的富文本面板中
                    cf.receiveMessage(fromName, msg.getContent());
                } else {
                    // 3. 窗口压根没创建过、或者被用户点叉关闭了（不可见）：
                    // 先强制开辟并弹出一个针对该好友的独立 ChatFrame 视窗，塞入缓存中，再把聊天正文塞进去渲染！
                    openChat(msg.getFromUserId(), fromName);
                    ChatFrame newCf = chatFrames.get(msg.getFromUserId());
                    if (newCf != null) {
                        newCf.receiveMessage(fromName, msg.getContent());
                    }
                }
                break;

            // 索取到了某用户的完整深度脱单档案数据
            case Message.PROTO_GET_PROFILE:
                showOrEditProfile(msg.getContent());
                break;

            // 服务器下发了文件保存成功等事件状态
            case Message.PROTO_SAVE_FILE:
                JOptionPane.showMessageDialog(this, msg.getContent(), "文件已保存", JOptionPane.INFORMATION_MESSAGE);
                break;

            // 收到朋友圈主列表动态包：直接透传路由给朋友圈子面板（postFeedPanel）去解包渲染
            case Message.PROTO_POST_LIST:
                if (postFeedPanel != null) postFeedPanel.updatePostList(msg.getContent());
                break;

            // 收到针对某条朋友圈动态的细分评论列表包
            case Message.PROTO_COMMENT_LIST:
                if (postFeedPanel != null) postFeedPanel.showComments(msg.getContent());
                break;

            // 针对朋友圈点赞、发动态、评论成功后的回执：触发朋友圈子面板当场刷新重绘
            case Message.PROTO_LIKE_POST:
            case Message.PROTO_CREATE_POST:
            case Message.PROTO_COMMENT_POST:
                if (postFeedPanel != null) postFeedPanel.refreshPosts();
                break;

            // 多条件组合高级筛选结果包：
            case Message.PROTO_FILTER_USERS:
                if (filterPanel != null) filterPanel.updateResults(msg.getContent());
                break;

            // 当有新的用户上线、或者别人断开下线时，服务器给全网群发的全局广播消息：强制大厅刷新本地的在线用户列表
            case Message.PROTO_USER_STATUS:
                requestOnlineUsers();
                break;
        }
    }

    /**
     * 基础数据预装载
     */
    private void loadInitialData() {
        requestOnlineUsers(); // 启动时自动索取一次在线用户
    }

    /**
     * 向服务器发送空包，以此索要当前在线的所有脱单用户简要数据串
     */
    private void requestOnlineUsers() {
        Message msg = new Message(Message.PROTO_ONLINE_USERS, userId, 0, "");
        clientSocket.sendMessage(msg);
    }

    /**
     * 解析服务器下发的在线多用户长文本流，并实时组装上线人员视图
     * @param data 网络传输正文（数据格式形如: "用户1ID::账号::昵称::性别::年龄::城市;;用户2数据;;用户3数据"）
     */
    public void updateOnlineUsers(String data) {
        onlineUserPanel.removeAll(); // 彻底推翻上一次的老历史小卡片

        // 兜底保护：若全网当前只有我一个人活着在线，给出提示
        if (data == null || data.isEmpty()) {
            onlineUserPanel.add(new JLabel("暂无其他在线用户"));
            onlineUserPanel.revalidate(); onlineUserPanel.repaint();
            return;
        }

        // 1. 依据大分隔符 ";;" 将所有的单人数据流撕裂开，转化成独立的个人文本串数组
        String[] users = data.split(";;");
        for (String user : users) {
            if (user.isEmpty()) continue;

            // 2. 依据小分隔符 "::" 切割出该在线用户的 6 项基础公开特征属性
            String[] parts = user.split("::");
            if (parts.length >= 6) {
                // 3. 核心调用：直接送给在线名片卡工厂，拼装出精致好看的白色卡片组件
                JPanel card = createOnlineUserCard(parts);
                onlineUserPanel.add(card); // 压入 Y 轴容器
                onlineUserPanel.add(Box.createVerticalStrut(3)); // 卡片横向加 3 像素的极窄呼吸距离
            }
        }
        // 刷新重绘
        onlineUserPanel.revalidate(); onlineUserPanel.repaint();
    }

    /**
     * 动态卡片流引擎：将单名在线用户的数据碎片拼接渲染为独立的白色互动区块
     */
    private JPanel createOnlineUserCard(String[] parts) {
        int targetId = Integer.parseInt(parts[0]);  // 该在线好友的用户ID
        String username = parts[1];                 // 账号
        String nickname = parts[2];                 // 昵称
        String gender = parts[3];                   // 性别
        String age = parts[4];                      // 年龄
        String city = parts[5];                     // 常驻交友城市

        // 生成本地唯一键缓存，形如 "小美 (xiaomei)" -> 1002，供反查
        String displayKey = nickname + " (" + username + ")";
        userNameMap.put(displayKey, targetId);

        // 实例化主卡片（边界布局，横横间距15，纵纵间距10）
        JPanel card = new JPanel(new BorderLayout(15, 10));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(220, 50, 100), 2), // 玫瑰红描线外边框
                BorderFactory.createEmptyBorder(15, 15, 15, 15)));          // 内部留白内距
        card.setBackground(Color.WHITE); // 纯白高雅卡片底色
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120)); // 强行束缚最高为120像素，防止被BoxLayout压扁

        // 【名片左侧栏】：2行2列网格布局，紧凑展示核心四项公开脱单标签
        JPanel infoPanel = new JPanel(new GridLayout(2, 2, 10, 8));
        infoPanel.setOpaque(false); // 设为透明！这样卡片底色变红时，网格内部也能完美透色，不产生白色补丁错觉
        Font font = new Font("微软雅黑", Font.PLAIN, 13);

        infoPanel.add(createInfoLabel("昵称:", nickname, font));
        infoPanel.add(createInfoLabel("性别:", "M".equals(gender) ? "男" : "女", font));
        infoPanel.add(createInfoLabel("年龄:", age + "岁", font));
        infoPanel.add(createInfoLabel("城市:", city, font));

        card.add(infoPanel, BorderLayout.CENTER);

        // 【名片右侧栏】：操作互动区，由两个动作按钮纵向排布
        JPanel actionPanel = new JPanel();
        actionPanel.setLayout(new BoxLayout(actionPanel, BoxLayout.Y_AXIS));
        actionPanel.setOpaque(false);
        actionPanel.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 0));

        // 按钮：触发拉起聊天
        JButton chatBtn = createActionButton("聊天", new Color(220, 50, 100));
        chatBtn.addActionListener(e -> {
            openChat(targetId, nickname); // 触发打开对话框
        });

        // 按钮：触发弹窗查看简要信息
        JButton detailBtn = createActionButton(" 详情", new Color(255, 100, 150));
        detailBtn.addActionListener(e -> {
            showOnlineUserDetailDialog(targetId, nickname, username, gender, age, city);
        });

        actionPanel.add(chatBtn);
        actionPanel.add(Box.createVerticalStrut(8)); // 按钮中间距 8 像素
        actionPanel.add(detailBtn);

        card.add(actionPanel, BorderLayout.EAST);

        // 绑定鼠标悬停换色动效
        card.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent e) {
                card.setBackground(new Color(255, 235, 242)); // 鼠标晃上去，卡片瞬间变为暧昧甜美的粉紫色背景
            }
            public void mouseExited(java.awt.event.MouseEvent e) {
                card.setBackground(Color.WHITE); // 鼠标划走，恢复素雅的纯白色
            }
        });

        return card;
    }

    /**
     * 弹出模态二级短弹窗：提供快速的一目了然的在线信息预览卡
     */
      private void showOnlineUserDetailDialog(int targetId, String nickname, String username,
                                            String gender, String age, String city) {
        JDialog dialog = new JDialog(this, "用户资料", Dialog.ModalityType.MODELESS); // 非阻塞式弹窗
        dialog.setSize(350, 260);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(new Color(255, 240, 245));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel infoPanel = new JPanel(new GridLayout(0, 2, 8, 6)); // 多行双列网格
        infoPanel.setBackground(new Color(255, 240, 245));

        infoPanel.add(new JLabel("昵称:")); infoPanel.add(new JLabel(nickname));
        infoPanel.add(new JLabel("用户名:")); infoPanel.add(new JLabel(username));
        infoPanel.add(new JLabel("性别:")); infoPanel.add(new JLabel("M".equals(gender) ? "男" : "女"));
        infoPanel.add(new JLabel("年龄:")); infoPanel.add(new JLabel(age + "岁"));
        infoPanel.add(new JLabel("城市:")); infoPanel.add(new JLabel(city));

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 5));
        btnPanel.setBackground(new Color(255, 240, 245));

        // 按钮：支持跨层从数据库调取他/她的最完整的隐私相亲档案信息
        JButton viewProfileBtn = new JButton("查看资料");
        viewProfileBtn.setFont(new Font("微软雅黑", Font.BOLD, 14));
        viewProfileBtn.setBackground(new Color(220, 50, 100));
        viewProfileBtn.setForeground(Color.WHITE);
        viewProfileBtn.setFocusPainted(false);
        viewProfileBtn.setOpaque(true);
        viewProfileBtn.setContentAreaFilled(true);
        viewProfileBtn.setBorderPainted(false);
        viewProfileBtn.addActionListener(e -> {
            // 将暗号参数 targetId 填入 content 传递给服务器，告知服务器我要看这个特定人的完整资料
            Message profileMsg = new Message(Message.PROTO_GET_PROFILE, userId, 0, String.valueOf(targetId));
            clientSocket.sendMessage(profileMsg);
        });

        JButton chatBtn = new JButton("发起聊天");
        chatBtn.setFont(new Font("微软雅黑", Font.BOLD, 14));
        chatBtn.setBackground(new Color(255, 100, 150));
        chatBtn.setForeground(Color.WHITE);
        chatBtn.setFocusPainted(false);
        chatBtn.setOpaque(true);
        chatBtn.setContentAreaFilled(true);
        chatBtn.setBorderPainted(false);
        chatBtn.addActionListener(e -> {
            openChat(targetId, nickname); // 直达聊天
            dialog.dispose(); // 关闭资料框
        });

        JButton closeBtn = new JButton("关闭");
        closeBtn.setFont(new Font("微软雅黑", Font.BOLD, 14));
        closeBtn.setBackground(Color.LIGHT_GRAY);
        closeBtn.setForeground(Color.WHITE);
        closeBtn.setFocusPainted(false);
        closeBtn.setOpaque(true);
        closeBtn.setContentAreaFilled(true);
        closeBtn.setBorderPainted(false);
        closeBtn.addActionListener(e -> dialog.dispose());

        btnPanel.add(viewProfileBtn);
        btnPanel.add(chatBtn);
        btnPanel.add(closeBtn);

        panel.add(infoPanel, BorderLayout.CENTER);
        panel.add(btnPanel, BorderLayout.SOUTH);
        dialog.add(panel);
        dialog.setVisible(true);
    }


    /**
     * 解析服务器反查得到的模糊关键字搜索出来的单身异性大长流数据
     * @param data 网络数据流内容（数据格式形如: 用户1ID::账号::昵称::性别::年龄::城市::职业;;用户2数据...）
     */
    private void updateSearchResults(String data) {
        searchResultPanel.removeAll(); // 洗干净老的搜索留存卡片

        if (data == null || data.isEmpty()) {
            JLabel noResult = new JLabel("未找到匹配的用户", SwingConstants.CENTER);
            noResult.setFont(new Font("微软雅黑", Font.PLAIN, 14));
            noResult.setForeground(Color.GRAY);
            noResult.setAlignmentX(Component.CENTER_ALIGNMENT);
            searchResultPanel.add(noResult);
            searchResultPanel.revalidate(); searchResultPanel.repaint();
            return;
        }

        // ";;" 拆分出多个不同的相亲对象对象
        String[] users = data.split(";;");
        for (String user : users) {
            if (user.trim().isEmpty()) continue;

            /*
             * 关键避坑设计：parts = user.split("::", -1);
             * 必须加上第二个参数 -1 限制项！
             * 含义：如果某个用户的“职业(occupation)”字段在数据库中是 NULL 或空串，
             * 不加 -1，Java 默认的 split 会强行把末尾的空元素给丢弃压缩掉，导致切出的 parts.length 变成 6。
             * 加上 -1 能够完美保留尾部的空字符串，确保 parts 长度绝对达到 7，从而保证程序的鲁棒性，绝对不发生数组越界 Bug。
             */
            String[] parts = user.split("::", -1);
            if (parts.length >= 7) {
                JPanel card = createSearchUserCard(parts); // 丢给搜索卡片工厂
                card.setAlignmentX(Component.LEFT_ALIGNMENT);
                searchResultPanel.add(card);
                searchResultPanel.add(Box.createVerticalStrut(8)); // 垂直卡片间距拉开 8 像素
            }
        }
        searchResultPanel.revalidate(); searchResultPanel.repaint();
    }

    /**
     * 动态搜索卡片流工厂：将带有职业标签的检索结果转换成美观的白色用户组件
     */
    private JPanel createSearchUserCard(String[] parts) {
        int targetId = Integer.parseInt(parts[0]);
        String username = parts[1];
        String nickname = parts[2];
        String gender = parts[3];
        String age = parts[4];
        String city = parts[5];
        String occupation = parts[6]; // 专属提取出来的职业属性
        String displayKey = nickname + " (" + username + ")";
        userNameMap.put(displayKey, targetId);

        JPanel card = new JPanel(new BorderLayout(15, 10));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(220, 50, 100), 2),
                BorderFactory.createEmptyBorder(15, 15, 15, 15)));
        card.setBackground(Color.WHITE);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 140)); // 比在线用户卡片略高（140像素），因为多出了职业行
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); // 当鼠标移入此结果区时，指针自动变成“小手”形状，极具网页级点击引导感

        // 3行2列的网格布局排列详细特征
        JPanel infoPanel = new JPanel(new GridLayout(3, 2, 10, 8));
        infoPanel.setBackground(Color.WHITE);
        Font font = new Font("微软雅黑", Font.PLAIN, 13);

        infoPanel.add(createInfoLabel("昵称:", nickname, font));
        infoPanel.add(createInfoLabel("性别:", "M".equals(gender) ? "👨 男" : "👩 女", font));
        infoPanel.add(createInfoLabel("年龄:", age + "岁", font));
        infoPanel.add(createInfoLabel("城市:", city, font));
        infoPanel.add(createInfoLabel("职业:", occupation, font));
        infoPanel.add(new JLabel()); // 占位符：用于填补GridLayout网格的右下角空缺，保证排版整齐不产生拉伸变宽

        card.add(infoPanel, BorderLayout.CENTER);

        // 右侧两个大按钮：发起私聊和全面阅档
        JPanel actionPanel = new JPanel();
        actionPanel.setLayout(new BoxLayout(actionPanel, BoxLayout.Y_AXIS));
        actionPanel.setBackground(Color.WHITE);
        actionPanel.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 0));

        JButton chatBtn = createActionButton("💬 聊天", new Color(220, 50, 100));
        chatBtn.addActionListener(e -> {
            openChat(targetId, nickname);
        });

        JButton detailBtn = createActionButton(" 详情", new Color(255, 100, 150));
        detailBtn.addActionListener(e -> {
            showUserDetailDialog(targetId, nickname, username, gender, age, city, occupation);
        });

        actionPanel.add(chatBtn);
        actionPanel.add(Box.createVerticalStrut(8));
        actionPanel.add(detailBtn);

        card.add(actionPanel, BorderLayout.EAST);

        // 悬停渲染特效
        card.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent e) {
                card.setBackground(new Color(255, 235, 242));
            }
            public void mouseExited(java.awt.event.MouseEvent e) {
                card.setBackground(Color.WHITE);
            }
        });

        return card;
    }

    /**
     * 工厂方法：快速构建网格内部基本单句公开标签文本
     */
    private JLabel createInfoLabel(String key, String value, Font font) {
        JLabel label = new JLabel(key + " " + value);
        label.setFont(font);
        return label;
    }

    /**
     * 工厂方法：快速构建右侧专用的扁平化长条操作大按钮
     */
    private JButton createActionButton(String text, Color bgColor) {
        JButton button = new JButton(text);
        button.setFont(new Font("微软雅黑", Font.BOLD, 13));
        button.setBackground(bgColor);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setBorderPainted(false);
        button.setPreferredSize(new Dimension(100, 35));
        button.setMaximumSize(new Dimension(100, 35));
        button.setAlignmentX(Component.CENTER_ALIGNMENT); // BoxLayout 内部组件水平居中对齐
        return button;
    }

    /**
     * 弹出二级模态短对话框：展现搜索切片得到的用户数据
     */
    private void showUserDetailDialog(int targetId, String nickname, String username,
                                      String gender, String age, String city, String occupation) {
        JDialog dialog = new JDialog(this, "用户资料", Dialog.ModalityType.MODELESS);
        dialog.setSize(350, 280);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(new Color(255, 240, 245));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel infoPanel = new JPanel(new GridLayout(0, 2, 8, 6));
        infoPanel.setBackground(new Color(255, 240, 245));

        infoPanel.add(new JLabel("昵称:")); infoPanel.add(new JLabel(nickname));
        infoPanel.add(new JLabel("性别:")); infoPanel.add(new JLabel("M".equals(gender) ? "男" : "女"));
        infoPanel.add(new JLabel("年龄:")); infoPanel.add(new JLabel(age + "岁"));
        infoPanel.add(new JLabel("城市:")); infoPanel.add(new JLabel(city));
        infoPanel.add(new JLabel("职业:")); infoPanel.add(new JLabel(occupation));

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 5));
        btnPanel.setBackground(new Color(255, 240, 245));

        JButton viewProfileBtn = new JButton("查看资料");
        viewProfileBtn.setFont(new Font("微软雅黑", Font.BOLD, 14));
        viewProfileBtn.setBackground(new Color(220, 50, 100));
        viewProfileBtn.setForeground(Color.WHITE);
        viewProfileBtn.setFocusPainted(false);
        viewProfileBtn.setOpaque(true);
        viewProfileBtn.setContentAreaFilled(true);
        viewProfileBtn.setBorderPainted(false);
        viewProfileBtn.addActionListener(e -> {
            Message profileMsg = new Message(Message.PROTO_GET_PROFILE, userId, 0, String.valueOf(targetId));
            clientSocket.sendMessage(profileMsg);
        });

        JButton chatBtn = new JButton("发起聊天");
        chatBtn.setFont(new Font("微软雅黑", Font.BOLD, 14));
        chatBtn.setBackground(new Color(255, 100, 150));
        chatBtn.setForeground(Color.WHITE);
        chatBtn.setFocusPainted(false);
        chatBtn.setOpaque(true);
        chatBtn.setContentAreaFilled(true);
        chatBtn.setBorderPainted(false);
        chatBtn.addActionListener(e -> {
            openChat(targetId, nickname);
            dialog.dispose();
        });

        JButton closeBtn = new JButton("关闭");
        closeBtn.setFont(new Font("微软雅黑", Font.BOLD, 14));
        closeBtn.setBackground(Color.LIGHT_GRAY);
        closeBtn.setForeground(Color.WHITE);
        closeBtn.setFocusPainted(false);
        closeBtn.setOpaque(true);
        closeBtn.setContentAreaFilled(true);
        closeBtn.setBorderPainted(false);
        closeBtn.addActionListener(e -> dialog.dispose());

        btnPanel.add(viewProfileBtn);
        btnPanel.add(chatBtn);
        btnPanel.add(closeBtn);

        panel.add(infoPanel, BorderLayout.CENTER);
        panel.add(btnPanel, BorderLayout.SOUTH);
        dialog.add(panel);
        dialog.setVisible(true);
    }

    /**
     * 核心业务设计（高安全性防重复弹窗算法）：唤起或激活与某个单身异性的私聊窗口
     * @param friendId 好友的目标用户ID
     * @param friendName 好友的昵称名字
     */
    private void openChat(int friendId, String friendName) {
        /*
         * 经典并发编程与窗口状态管理闭环：
         * 1. 首先检查 chatFrames 缓存 Map 里有没有这个 friendId 对应的窗口？
         * 2. 如果有，继续看其 .isVisible() 是否为真？（防止用户点叉关闭了导致窗口虽在内存但看不见）
         * 3. 如果以上两个条件任何一个不满足，说明本地屏幕上目前绝对看不到这个会话，此时必须立刻执行：
         * new ChatFrame(...) 创建全新窗口，并死死塞入 chatFrames 映射库中建立控制锚点。
         */
        if (!chatFrames.containsKey(friendId) || !chatFrames.get(friendId).isVisible()) {
            ChatFrame cf = new ChatFrame(clientSocket, userId, userNickname, friendId, friendName);
            chatFrames.put(friendId, cf); // 装载入网格缓存
            cf.setVisible(true); // 浮现
        } else {
            /*
             * 4. 如果窗口在内存里有，而且本来就是打开显现出来的：
             * 绝对不去重复执行 new 开辟新内存窗口（那会导致屏幕上弹出一万个一模一样的微信聊天框导致系统崩溃）。
             * 而是调用著名的 .toFront() 方法，强行把这个已经存在的老聊天视窗，从层层重叠的窗口最底下拔出来，
             * 放到用户肉眼可见的最前端高亮正中央，极其流畅自然。
             */
            chatFrames.get(friendId).toFront();
        }
    }

    /**
     * 接管服务器返回的用户隐私超长档案字符大长流，决定展示行为
     * @param data 服务器捞出来的某用户在数据库对应的全量字段串（包含15个隐私大字段）
     */
    private void showOrEditProfile(String data) {
        String[] parts = data.split("::");
        if (parts.length >= 15) {
            int profileUserId = Integer.parseInt(parts[0]); // 这个资料包属于哪位用户的ID？

            // 情况一：如果查到的这个人就是“我自己”，说明是我在大厅点击了“修改自己的资料”按钮
            if (profileUserId == userId) {
                // 实例化可编辑、带保存动作的多表单 ProfileFrame 档案修改框，并把原始数据和长连接灌进去渲染
                ProfileFrame pf = new ProfileFrame(this, clientSocket, userId, data);
                pf.setVisible(true);
            } else {
                // 情况二：如果是看别人的资料，说明是我在大厅点击了别人的“查看资料”大按钮
                // 此时出于安全保护与只读规范，不弹编辑框，而是用 StringBuilder 精细编排一段整齐好看的只读脱单报告文本
                StringBuilder sb = new StringBuilder();
                sb.append("用户ID: ").append(parts[0]).append("\n");
                sb.append("用户名: ").append(parts[1]).append("\n");
                sb.append("昵称: ").append(parts[2]).append("\n");
                sb.append("性别: ").append(parts[3].equals("M") ? "男" : "女").append("\n");
                sb.append("年龄: ").append(parts[4]).append("岁\n");
                sb.append("城市: ").append(parts[7]).append("\n");
                sb.append("职业: ").append(parts[8]).append("\n");
                sb.append("爱好: ").append(parts[9]).append("\n");
                sb.append("自我介绍: ").append(parts[10]).append("\n");
                sb.append("身高: ").append(parts.length > 11 ? parts[11] : "").append("cm\n");
                sb.append("学历: ").append(parts.length > 12 ? parts[12] : "").append("\n");
                sb.append("月薪: ").append(parts.length > 13 ? parts[13] : "").append("\n");
                sb.append("已定居: ").append(parts.length > 14 && "1".equals(parts[14]) ? "是" : "否");

                // 以纯净的只读大文本信息提示框形式，端庄优雅地展现给当前审查人
                JOptionPane.showMessageDialog(this, sb.toString(), "用户资料", JOptionPane.INFORMATION_MESSAGE);
            }
        }
    }


    /**
     * 辅助工具：正则表达式字符切割，精确剥离多余括号，提取出干净的昵称字符串
     */
    private String extractName(String display) {
        int start = display.indexOf(" ");
        int end = display.indexOf("(");
        if (start > 0 && end > start) return display.substring(start + 1, end).trim();
        return display;
    }

    /**
     * 辅助工具：依据一个离散的用户主键数字 ID，反方向去缓存内存库中拼凑查出其对应的文本昵称
     */
    private String getUsernameFromId(int uid) {
        for (Map.Entry<String, Integer> e : userNameMap.entrySet()) {
            if (e.getValue() == uid) {
                return extractName(e.getKey()); // 成功提取名字
            }
        }
        return "用户" + uid; // 实在查不到时的兜底防御称呼
    }

    /**
     * 核心业务：安全、优雅地注销系统会话
     */
    private void doLogout() {
        // 1. 发送告别信号包 PROTO_LOGOUT 告知服务器：我准备下了，请把我从全局在线单身数据库里抹去，并向全网广播我的下线消息
        Message logoutMsg = new Message(Message.PROTO_LOGOUT, userId, 0, "");
        clientSocket.sendMessage(logoutMsg);

        // 2. 掐断本地这端 Socket 物理管道资源
        clientSocket.disconnect();

        JOptionPane.showMessageDialog(this, "已退出登录");

        // 3. 重新唤起最初的起点：登录 stage
        new LoginFrame().setVisible(true);
        // 4. 清理并销毁整个大厅窗口，交还 JVM 回收器处理
        dispose();
    }

    // ---- 供选项卡容器在初始化时，跨层提取并绑定子标签面板对象的方法 ----
    private JPanel createPostFeedPanel() {
        postFeedPanel = new PostFeedPanel(clientSocket, userId); return postFeedPanel;
    }
    private JPanel createFilterPanel() {
        filterPanel = new FilterPanel(clientSocket, userId, userNickname); return filterPanel;
    }
}