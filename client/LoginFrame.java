package client;

import model.Message;
import util.Constants;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/**
 * 线上婚恋交友系统 - 用户客户端登录界面 (Swing GUI)
 * * 功能描述：
 * 作为程序运行后的第一个前台视觉载体，具备引导用户输入账密、后台静默与服务端建立 Socket 握手、
 * 支持异步获取鉴权结果以及在登录成功后安全销毁自身并向大厅主界面（`MainFrame`）转场跳转的功能。
 */
public class LoginFrame extends JFrame {
    // ---- 界面文本框与交互组件 ----
    private JTextField usernameField;     // 单行文本框：供用户输入登录账号
    private JPasswordField passwordField; // 密码框：具备小圆点遮蔽特效，用于输入敏感登录密码
    private JButton loginButton;          // “登 录”动作触发按钮
    private JButton registerButton;       // “注 册”跳转触发按钮
    private JLabel statusLabel;           // 状态栏标签：动态提示网络状态或鉴权进度（如：正在连接、登录成功、登录失败）

    // ---- 后台网络与全局会话属性 ----
    private ClientSocket clientSocket;    // 当前客户端持有的全局专属长连接网络套接字句柄
    private int userId;                   // 服务器鉴权成功后分配并回传的全局唯一用户 ID
    private String userNickname;          // 服务器反查并回传的当前登录用户的个人昵称

    /**
     * 登录窗口构造函数
     */
    public LoginFrame() {
        setTitle("线上婚恋交友系统 - 登录"); // 设置窗口顶层标题栏文本
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); // 设置关闭行为：点击关闭按钮直接彻底销毁进程，释放 JVM 内存
        setSize(420, 350); // 固定窗体尺寸：宽 420 像素，高 350 像素
        setLocationRelativeTo(null); // 让登录窗口在电脑全屏幕区域内绝对居中显示
        setResizable(false); // 禁止用户通过拉伸鼠标改变窗口尺寸，从前端根源防止组件排版严重错位

        initUI(); // 调用SwingUI
        connectToServer(); // 启动后台异步线程，连线婚恋系统服务端
    }

    private void initUI() {
        // 1. 创建主承载大面板，采用边界布局
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(new Color(255, 240, 245)); // 设置符合交友系统定位的温馨淡粉色背景

        // --- 系统大标题 ---
        JLabel titleLabel = new JLabel(" 线上婚恋交友系统 ", SwingConstants.CENTER);
        titleLabel.setFont(new Font("微软雅黑", Font.BOLD, 22)); // 采用 22 号微软雅黑加粗字体
        titleLabel.setForeground(new Color(220, 50, 100)); // 经典浪漫玫瑰红/婚恋红
        // 设置外部署白边距（上边距 25 像素，左右 0，下边距 10 像素）拉开视觉透气感，避免顶部太拥挤
        titleLabel.setBorder(BorderFactory.createEmptyBorder(25, 0, 10, 0));
        mainPanel.add(titleLabel, BorderLayout.NORTH); // 将标题压入边界布局的最上方

        // --- 网格组合输入表单面板 ---
        // 采用网格组布局，可以极其精准地对齐各种长短不一的组件标签与框
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBackground(new Color(255, 240, 245)); // 保持底色一致
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL; // 规定格子内部的组件可以在水平方向自动拉伸填满
        gbc.insets = new Insets(8, 20, 8, 20); // 规定每个格子内元素的四周留白内边距（上、左、下、右各留出间隙）

        // 【第一行】：放置“用户名”字样标签及对应的文本框
        JLabel userLabel = new JLabel("用户名");
        userLabel.setFont(new Font("微软雅黑", Font.PLAIN, 14));
        usernameField = new JTextField(15); // 设置输入框初始默认列宽为 15 列字符宽
        usernameField.setFont(new Font("微软雅黑", Font.PLAIN, 14));

        gbc.gridx = 0; gbc.gridy = 0; // 指定放置坐标为网格的第一行左侧 (0,0) 位置
        formPanel.add(userLabel, gbc);
        gbc.gridx = 1;                // 移向第一行的右侧 (1,0) 位置
        formPanel.add(usernameField, gbc);

        // 【第二行】：放置“密码”字样标签与回显掩码框
        JLabel passLabel = new JLabel("密码:");
        passLabel.setFont(new Font("微软雅黑", Font.PLAIN, 14));
        passwordField = new JPasswordField(15); // 密码框具备小圆点隐藏特效，防止明文外泄
        passwordField.setFont(new Font("微软雅黑", Font.PLAIN, 14));

        gbc.gridx = 0; gbc.gridy = 1; // 指定放置坐标为第二行的左侧 (0,1) 位置
        formPanel.add(passLabel, gbc);
        gbc.gridx = 1;                // 移向第二行的右侧 (1,1) 位置
        formPanel.add(passwordField, gbc);

        mainPanel.add(formPanel, BorderLayout.CENTER); // 将组装好的表单面板压入主面板的正中央

        // --- 底部功能控制按钮集群 ---
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 10)); // 流式布局居中，横间距 15，纵间距 10
        buttonPanel.setBackground(new Color(255, 240, 245));

        // 登录按钮外观
        loginButton = new JButton("登 录");
        loginButton.setFont(new Font("微软雅黑", Font.BOLD, 14));
        loginButton.setBackground(new Color(220, 50, 100)); // 核心高亮玫瑰红
        loginButton.setForeground(Color.WHITE); // 字体设为纯白
        loginButton.setFocusPainted(false);     // 剔除点击或获得焦点时按钮内部出现的生硬虚线框
        loginButton.setOpaque(true);            // 确保背景颜色不透明，使其在不同平台上稳定渲染
        loginButton.setContentAreaFilled(true);  // 填充按钮内容区域
        loginButton.setBorderPainted(false);    // 抛弃操作系统默认难看的原生突起机械外边框
        loginButton.setPreferredSize(new Dimension(100, 35)); // 强行固定该按钮的黄金比例宽高尺寸

        // 注册按钮外观精细化定制（采用较浅的粉色拉开主次，视觉上凸显主按钮）
        registerButton = new JButton("注 册");
        registerButton.setFont(new Font("微软雅黑", Font.BOLD, 14));
        registerButton.setBackground(new Color(255, 150, 180));
        registerButton.setForeground(Color.WHITE);
        registerButton.setFocusPainted(false);
        registerButton.setOpaque(true);
        registerButton.setContentAreaFilled(true);
        registerButton.setBorderPainted(false);
        registerButton.setPreferredSize(new Dimension(100, 35));

        // 将功能按钮装入底部的流式面板中
        buttonPanel.add(loginButton);
        buttonPanel.add(registerButton);

        // 初始化底层实时网络连线状态提示标签
        statusLabel = new JLabel("正在连接服务器...", SwingConstants.CENTER);
        statusLabel.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        statusLabel.setForeground(Color.GRAY); // 默认显示中庸的灰色提示
        buttonPanel.add(statusLabel);

        mainPanel.add(buttonPanel, BorderLayout.SOUTH); // 将按钮与状态小底盘贴在主大面板的最底部

        add(mainPanel); // 将总装完毕的大面板贴入 JFrame 窗体底座中

        // --- 事件监听器联动绑定 ---
        loginButton.addActionListener(e -> doLogin()); // 点击登录按钮时触发登录检测与打包发送逻辑
        registerButton.addActionListener(e -> {
            // 点击注册按钮时，新实例化一个 RegisterFrame 注册窗口，并把当前的网络连接 clientSocket 传过去共享同一根管道
            new RegisterFrame(clientSocket).setVisible(true);
        });
        passwordField.addActionListener(e -> doLogin()); // 提升用户便利体验：在密码框里输入完直接敲“回车键（Enter）”也能直接触发登录
    }

    //初始化网络配置并向远程服务端建立长连接
    private void connectToServer() {
        clientSocket = new ClientSocket(); // 实例化客户端套接字管理对象

        // 注册观察者接口，订阅并监听网络层抛出的底层网络包动态
        clientSocket.setMessageListener(new ClientSocket.MessageListener() {
            @Override
            public void onMessageReceived(Message msg) {
                // 收到任意网络消息后在控制台打印调试追踪日志
                System.out.println("[LoginFrame] 收到消息 protocol=" + msg.getProtocol());

                /*
                 * Swing 线程安全：
                 * 此时代码运行在 ClientSocket 的后台网络异步接收线程中，直接在此线程中修改 UI
                 * （如弹窗、刷新文本、切换窗口）会引发多线程并发修改渲染树的故障冲突。
                 * 必须使用 SwingUtilities.invokeLater() 将业务委派给专门的“事件分发线程（EDT）”安全排队执行。
                 */
                SwingUtilities.invokeLater(() -> handleMessage(msg));
            }

            @Override
            public void onConnectionStatus(boolean connected, String message) {
                // 同样跨线程回到 EDT 线程中去安全地修改状态条、控制按钮的可用性
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText(message); // 显示连线提示
                    if (connected) {
                        statusLabel.setForeground(new Color(0, 150, 0)); // 绿字提示握手联通成功
                        loginButton.setEnabled(true);   // 恢复并激活按钮点击权限
                        registerButton.setEnabled(true);
                    } else {
                        statusLabel.setForeground(Color.RED); // 红字提示掉线或连接失败
                        loginButton.setEnabled(false);  // 冻结并禁用点击权限，防止无网盲目点击引发内存异常
                        registerButton.setEnabled(false);
                    }
                });
            }
        });

        // 核心多线程技术：必须开辟新线程发起网络连线！
        // 因为 Socket 建立连接是强阻塞操作，如果不加这一步新线程包裹，在服务器没启动的情况下，客户端窗口会彻底假死白屏几秒钟无法拖动，严重影响用户初始化体验。
        new Thread(() -> {
            // 读取常量类里的服务器全局端口，连接本地回环地址（127.0.0.1）
            clientSocket.connect("127.0.0.1", Constants.SERVER_PORT);
        }).start(); // 瞬间启动连线线程
    }

    //提取输入表单并向服务器投送登录鉴权数据包
    private void doLogin() {
        String username = usernameField.getText().trim(); // 获取用户账号，trim() 剔除两端由于手滑误打的无用空格
        String password = new String(passwordField.getPassword()).trim(); // 将高密安全型的密码数组转换为明文字符串并剔除空格

        // 前端防御性非空拦截校验
        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请输入用户名和密码", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }

        System.out.println("[LoginFrame] 发送登录请求: username=" + username);
        statusLabel.setText("正在登录...");
        statusLabel.setForeground(Color.GRAY);
        loginButton.setEnabled(false); // 暂时冻结登录按钮，防止网络慢或波动时用户疯狂连续点击发送垃圾请求包


         //将账号和密码通过双冒号 "::" 融合为高压缩度的单长字符串流，拼出的数据包内容正文形如: "zhangsan::123456"
         //传输包协议类型类型规定为：Message.PROTO_LOGIN
        Message loginMsg = new Message(Message.PROTO_LOGIN, 0, 0, username + "::" + password);
        // 通过 Socket 管道序列化发射给服务器进行数据库验证
        clientSocket.sendMessage(loginMsg);
    }

    private void handleMessage(Message msg) {
        System.out.println("[LoginFrame] 处理消息 protocol=" + msg.getProtocol());
        // 利用 switch 语句分流不同的服务器返回指令类型
        switch (msg.getProtocol()) {

            // 情况一：服务器验证后放行，下发登录成功指令
            case Message.PROTO_LOGIN_SUCCESS:
                // 拆解包内附带的全局 Session 用户信息
                // 服务器成功后下发的内容格式如: "用户ID::用户名::用户昵称"
                String[] parts = msg.getContent().split("::");
                userId = Integer.parseInt(parts[0]); // 提取全局会话主键 ID
                userNickname = parts[2];            // 提取对方反查数据库得到的个人昵称

                JOptionPane.showMessageDialog(this, "登录成功！欢迎 " + userNickname);
                // 跃迁跳转到系统核心主界面大厅
                openMainFrame();
                break;

            // 情况二：服务器验证不通过，下发登录失败指令
            case Message.PROTO_LOGIN_FAIL:
                statusLabel.setText("登录失败");
                statusLabel.setForeground(Color.RED); // 状态栏标红
                loginButton.setEnabled(true);         // 重新解冻登录按钮，给用户重新输入的修改重试机会
                // 将服务器回传回来的失败详情（如 msg.getContent() = "密码错误，请重新输入"）以错误警告弹框形式告知用户
                JOptionPane.showMessageDialog(this, msg.getContent(), "登录失败", JOptionPane.ERROR_MESSAGE);
                break;
        }
    }

    private void openMainFrame() {
        System.out.println("[LoginFrame] 打开主界面");
        // 实例化系统的核心主界面框架（MainFrame），并将网络套接字句柄、用户 ID、用户昵称作为全局 Session 会话凭证通过构造器向下注入透传
        MainFrame mainFrame = new MainFrame(clientSocket, userId, userNickname);
        mainFrame.setVisible(true); // 让主大厅大舞台浮现显示出来
        this.dispose(); // 彻底隐退并销毁当前的登录小 stage 窗口，释放内存资源
    }
    public static void main(String[] args) {
        try {
            // 获取当前操作系统的原生界面渲染引擎风格（LookAndFeel），使应用具有原生窗体质感
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace(); // 失败后退回到 Java 跨平台默认的 Metal 皮肤风格，程序不会崩溃
        }
        // 以绝对线程安全的方式，将创建并打开登录主界面的任务放入 Swing 的事件派发线程中异步挂起执行
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}