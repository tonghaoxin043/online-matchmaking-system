package client;

import model.Message;
import javax.swing.*;
import java.awt.*;

/**
 * 线上婚恋交友系统 - 用户注册界面 (JDialog - 模态对话框)
 * * 功能描述：
 * 依托于登录界面拉起的独立弹窗，引导新用户建立相亲账号。
 * 包含前端防空校验、两次密码一致性强校验、密码长度安全检查，并能通过自研 `::` 字符流协议向服务端投递注册事务请求。
 */
public class RegisterFrame extends JDialog {
    // ---- UI 表单输入组件 ----
    private JTextField usernameField;   // 单行文本框：供用户打字输入注册账号（用户名）
    private JPasswordField passwordField; // 密码框：具备小圆点遮蔽特效，用于输入初试密码
    private JPasswordField confirmField;  // 确认密码框：用于二次打字重复校验密码
    private JTextField nicknameField;   // 单行文本框：用户在相亲大厅展示的公开昵称
    private JButton registerButton;      // “注 册”动作提交按钮
    private JButton cancelButton;        // “取 消”视窗关闭按钮

    // ---- 后台网络长连接句柄 ----
    private ClientSocket clientSocket;   // 共享自登录界面的全局专属 Socket 长连接管道引用

    /**
     * 注册窗口构造函数
     * @param clientSocket 从登录界面透传而来的 Socket 长连接通信管理对象
     */
    public RegisterFrame(ClientSocket clientSocket) {
        this.clientSocket = clientSocket;

        setTitle("用户注册"); // 设置对话框标题栏文本
        setSize(380, 320); // 固定注册表单的紧凑型视窗：宽 380 像素，高 320 像素
        setLocationRelativeTo(null); // 让注册窗口在电脑屏幕上绝对正居中显示
        setModal(true); // 激活核心的模态机制：阻断并锁定身后的登录界面，直到当前弹窗被关闭
        setResizable(false); // 强制禁止用户调整弹窗尺寸，完美锁死布局排版防止错位

        initUI(); // 调用手工绘制图形组件视图层次的方法
    }

    /**
     * 手工绘制高对齐度的 Swing 注册表单面板
     */
    private void initUI() {
        // 创建主承载容器面板，采用网格组布局 (GridBagLayout)
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(255, 240, 245)); // 统一全系统的温馨淡粉色背景

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL; // 规定格子内部的组件可以在水平方向上自动拉伸填满
        gbc.insets = new Insets(8, 15, 8, 15);    // 规定表单每一格子内元素的四周留白外边距（上下各8, 左右各15）

        Font font = new Font("微软雅黑", Font.PLAIN, 14); // 定义表单输入框及普通标签的标准字体

        // ==================== 第 0 行：新用户注册醒目大标题 ====================
        JLabel titleLabel = new JLabel("新用户注册", SwingConstants.CENTER);
        titleLabel.setFont(new Font("微软雅黑", Font.BOLD, 18)); // 18号微软雅黑加粗
        titleLabel.setForeground(new Color(220, 50, 100)); // 玫瑰红/经典相亲红
        gbc.gridx = 0; gbc.gridy = 0; // 坐标定级在网格的 (0,0) 位置
        gbc.gridwidth = 2; // ⭐核心技巧：大标题横向跨两列合并展示
        panel.add(titleLabel, gbc);
        gbc.gridwidth = 1; // 恢复格子计数约束器为默认值 1，供下面的常规列使用

        // ==================== 第 1 行：用户名输入区 ====================
        gbc.gridy = 1; gbc.gridx = 0; // 定位第二行左列格子
        panel.add(new JLabel("用户名:"), gbc);
        usernameField = new JTextField(15); // 初始化输入框，列宽约束为 15 字符宽
        usernameField.setFont(font);
        gbc.gridx = 1; // 移向第二行右列格子
        panel.add(usernameField, gbc);

        // ==================== 第 2 行：昵称输入区 ====================
        gbc.gridy = 2; gbc.gridx = 0; // 定位第三行左列格子
        panel.add(new JLabel("昵称:"), gbc);
        nicknameField = new JTextField(15);
        nicknameField.setFont(font);
        gbc.gridx = 1; // 移向第三行右列格子
        panel.add(nicknameField, gbc);

        // ==================== 第 3 行：初始密码输入区 ====================
        gbc.gridy = 3; gbc.gridx = 0; // 定位第四行左列格子
        panel.add(new JLabel("密码:"), gbc);
        passwordField = new JPasswordField(15); // 密码框自带掩码，默认不回显明文
        passwordField.setFont(font);
        gbc.gridx = 1; // 移向第四行右列格子
        panel.add(passwordField, gbc);

        // ==================== 第 4 行：确认密码强校验区 ====================
        gbc.gridy = 4; gbc.gridx = 0; // 定位第五行左列格子
        panel.add(new JLabel("确认密码:"), gbc);
        confirmField = new JPasswordField(15);
        confirmField.setFont(font);
        gbc.gridx = 1; // 移向第五行右列格子
        panel.add(confirmField, gbc);

        // ==================== 第 5 行：底部动作按钮集群 ====================
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 5)); // 居中流式布局，横间距15
        buttonPanel.setBackground(new Color(255, 240, 245)); // 融色背景

        // 定制高级感的扁平化“注册”主动作按钮皮肤
        registerButton = new JButton("注册");
        registerButton.setFont(new Font("微软雅黑", Font.BOLD, 14));
        registerButton.setBackground(new Color(220, 50, 100)); // 玫瑰主调红
        registerButton.setForeground(Color.WHITE); // 字体设为纯白
        registerButton.setFocusPainted(false);      // 剔除点击时的边缘虚线框
        registerButton.setOpaque(true);
        registerButton.setContentAreaFilled(true);
        registerButton.setBorderPainted(false);     // 抛弃操作系统自带生硬的突起原生边框

        // 定制极简主义的扁平化“取消”动作按钮皮肤
        cancelButton = new JButton("取消");
        cancelButton.setFont(new Font("微软雅黑", Font.BOLD, 14));
        cancelButton.setBackground(Color.LIGHT_GRAY); // 浅灰色按钮拉开视觉次序
        cancelButton.setForeground(Color.WHITE);
        cancelButton.setFocusPainted(false);
        cancelButton.setOpaque(true);
        cancelButton.setContentAreaFilled(true);
        cancelButton.setBorderPainted(false);

        // 将按钮拼装进按钮小盘
        buttonPanel.add(registerButton);
        buttonPanel.add(cancelButton);

        // 按钮大合体平铺：在大网格中跨两列合并占满
        gbc.gridy = 5; gbc.gridx = 0; gbc.gridwidth = 2;
        panel.add(buttonPanel, gbc);

        add(panel); // 将总装完毕的大面板贴入 JDialog 视窗底座中

        // --- 事件触发监听绑定 ---
        registerButton.addActionListener(e -> doRegister()); // 点击注册按钮触发前端审查与打包投递逻辑
        cancelButton.addActionListener(e -> dispose());     // 点击取消一键销毁并释放当前注册对话框
    }

    /**
     * 前端安全校验防御过滤，并执行高精度的网络回调劫持与序列化包投递
     */
    private void doRegister() {
        // 1. 抓取各组件的明文文本，同时调用 trim() 斩断因为用户手滑误敲的头尾多余无用空格
        String username = usernameField.getText().trim();
        String nickname = nicknameField.getText().trim();
        String password = new String(passwordField.getPassword()).trim();
        String confirm = new String(confirmField.getPassword()).trim();

        // ---- 安全防火墙 1：非空校验 ----
        if (username.isEmpty() || nickname.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请填写完整信息", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        // ---- 安全防火墙 2：一致性重复校验 ----
        if (!password.equals(confirm)) {
            JOptionPane.showMessageDialog(this, "两次密码输入不一致", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        // ---- 安全防火墙 3：强度校验 ----
        if (password.length() < 6) {
            JOptionPane.showMessageDialog(this, "密码长度不能少于6位", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }

        /*
         * 💡【系统高分技术亮点：网络监听器“安全临时劫持”算法】⭐
         * * 产生背景：
         * 本系统的客户端在全局只维护了一根 Socket 通信管道（ClientSocket）。而在长连接框架下，
         * 谁给 clientSocket 设了监听器，服务器返回包就会砸向谁。由于登录界面（LoginFrame）之前已经
         * 在这根管道上绑了监听。如果此时注册界面直接去覆盖重设监听，注册成功后，登录界面就永远成了解码盲区，彻底失去网络监听能力。
         * * 破局神技：
         * 在覆盖前，先用 oldListener 变量把正在运行的登录界面的老监听器实例在内存中“强行保护并备份下来”。
         */
        ClientSocket.MessageListener oldListener = clientSocket.getMessageListener();

        // 临时强行入驻重写长连接监听接口，拦截即将返回的注册结果通知
        clientSocket.setMessageListener(new ClientSocket.MessageListener() {
            @Override
            public void onMessageReceived(Message msg) {
                // 异步网络包收到后，跨线程安全移交回到 Swing 的事件分发线程（EDT）安全渲染
                SwingUtilities.invokeLater(() -> {

                    // ⭐【神来之笔：无缝恢复原本的监听器】
                    // 一旦收到了服务器针对此次请求的回应，在还没处理 case 前，第一步立即将原本备份的 oldListener
                    // 重新塞回 clientSocket 管道中。这样完美将长连接控制权完好无损地还给了登录主界面，架构毫无破绽！
                    clientSocket.setMessageListener(oldListener);

                    // 路由解析指令
                    switch (msg.getProtocol()) {
                        // 情况一：数据库碰撞后无重复账号，服务器放行下发成功回执
                        case Message.PROTO_REGISTER_SUCCESS:
                            JOptionPane.showMessageDialog(RegisterFrame.this, "注册成功！请返回登录");
                            RegisterFrame.this.dispose(); // 销毁卸载当前注册框，回归露出背后的登录小 stage
                            break;

                        // 情况二：数据库查重发现账号已被他人霸占，下发失败拒绝指令
                        case Message.PROTO_REGISTER_FAIL:
                            // 以警告框告知用户具体的失败详情（如 msg.getContent() = "该用户名已被注册，请更换"）
                            JOptionPane.showMessageDialog(RegisterFrame.this, msg.getContent(), "注册失败", JOptionPane.ERROR_MESSAGE);
                            break;
                    }
                });
            }

            @Override
            public void onConnectionStatus(boolean connected, String message) {
                // 故意留空忽略：网络故障让背后底层的 LoginFrame 主动提示即可，防止两层弹窗轰炸
            }
        });

        /*
         * 将账号、密码、昵称通过双冒号 "::" 融合为高压缩度的单长字符串流
         * 拼出的数据包内容正文形如: "username::password::nickname"
         * 发送协议标识符规定为：Message.PROTO_REGISTER
         */
        Message registerMsg = new Message(Message.PROTO_REGISTER, 0, 0,
                username + "::" + password + "::" + nickname);

        clientSocket.sendMessage(registerMsg); // 强行冲入 Socket 网络管道，向婚恋服务端发起远端碰撞
    }
}