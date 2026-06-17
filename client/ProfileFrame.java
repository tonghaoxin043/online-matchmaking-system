package client;

import model.Message;
import javax.swing.*;
import java.awt.*;

/**
 * 线上婚恋交友系统 - 个人资料修改视窗
 * * 功能描述：
 * 当用户在主界面点击“个人资料”时弹起。
 * 并允许用户对 13 个深度核心相亲维度的资料进行修改，最终无缝同步回数据库。
 */
public class ProfileFrame extends JDialog {
    // ---- 后台网络与 Session 会话引用 ----
    private ClientSocket clientSocket; // 客户端网络套接字句柄
    private int userId;                // 当前登录用户自身的唯一主体 ID

    // ---- UI 表单输入组件集群（高内聚 13 大相亲字段） ----
    private JTextField nicknameField;   // 昵称文本框
    private JTextField ageField;        // 年龄文本框
    private JTextField phoneField;      // 电话号码文本框
    private JTextField emailField;      // 电子邮箱文本框
    private JTextField cityField;       // 常驻城市文本框
    private JTextField occupationField; // 个人职业文本框
    private JTextField hobbyField;       // 兴趣爱好文本框
    private JTextField heightField;     // 身高(cm)文本框
    private JTextField educationField;  // 学历文本框
    private JTextField salaryField;     // 月薪/收入文本框
    private JComboBox<String> genderCombo;  // 性别下拉框（M 男 / F 女）
    private JComboBox<String> settledCombo; // 在目标城市是否已定居下拉框（否 / 是）
    private JTextArea introArea;        // 多行文本域：深度的脱单自我介绍/爱情宣言

    /**
     * 个人资料视窗构造函数
     * @param parent 依托的父级窗口句柄（通常传入大厅 MainFrame），用于保持居中依附
     * @param clientSocket 全局长连接套接字
     * @param userId 当前用户ID
     * @param data 从服务器预先查出来的该用户现有的全量原始特征字符串（允许为 null 或空）
     */
    public ProfileFrame(JFrame parent, ClientSocket clientSocket, int userId, String data) {
        // 调用父类 JDialog 构造方法：设置父窗体、弹窗标题、以及开启 Modal（模态）强阻断机制
        // 模态机制核心作用：弹窗不关闭，用户无法点击或操作后面的主大厅，确保业务流程的专注度
        super(parent, "编辑个人资料", true);
        this.clientSocket = clientSocket;
        this.userId = userId;

        setSize(500, 600); // 设定标准的表单大视窗：宽 500 像素，高 600 像素
        setLocationRelativeTo(parent); // 强制让弹窗完美居中在父窗口（大厅）正中央，视觉极佳

        initUI(); // 触发手工精细化网格组表单排版

        // 如果服务器回传的初始原始数据流不为空，则立即触发数据回显反填引擎
        if (data != null && !data.isEmpty()) {
            loadData(data);
        }
    }

    /**
     * 手工绘制高密度的表单格口布局（GridBagLayout 精准对齐）
     */
    private void initUI() {
        // 创建容器面板，采用网格组布局 (GridBagLayout)
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(255, 240, 245)); // 浪漫温馨淡粉色背景

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL; // 约束格子内部的输入框在水平方向上自动拉伸填满
        gbc.insets = new Insets(5, 15, 5, 15);    // 设置表单行与行、列与列之间的安全内边距（上5, 左15, 下5, 右15）

        Font font = new Font("微软雅黑", Font.PLAIN, 14); // 统一定义表单内的标准正文字体
        int y = 0; // 声明动态行坐标定位器，利用 y++ 让代码后期维护扩展极其方便，彻底避免数格子的痛苦

        // ---- 行组 1：昵称 ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("昵称:"), gbc);
        nicknameField = new JTextField(15); nicknameField.setFont(font);
        gbc.gridx = 1; panel.add(nicknameField, gbc);

        // ---- 行组 2：性别 ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("性别:"), gbc);
        genderCombo = new JComboBox<>(new String[]{"M", "F"}); genderCombo.setFont(font);
        gbc.gridx = 1; panel.add(genderCombo, gbc);

        // ---- 行组 3：年龄 ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("年龄:"), gbc);
        ageField = new JTextField(15); ageField.setFont(font);
        gbc.gridx = 1; panel.add(ageField, gbc);

        // ---- 行组 4：身高 ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("身高(cm):"), gbc);
        heightField = new JTextField(15); heightField.setFont(font);
        gbc.gridx = 1; panel.add(heightField, gbc);

        // ---- 行组 5：学历 ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("学历:"), gbc);
        educationField = new JTextField(15); educationField.setFont(font);
        gbc.gridx = 1; panel.add(educationField, gbc);

        // ---- 行组 6：月薪 ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("月薪:"), gbc);
        salaryField = new JTextField(15); salaryField.setFont(font);
        gbc.gridx = 1; panel.add(salaryField, gbc);

        // ---- 行组 7：已定居 ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("已定居:"), gbc);
        settledCombo = new JComboBox<>(new String[]{"否", "是"}); settledCombo.setFont(font);
        gbc.gridx = 1; panel.add(settledCombo, gbc);

        // ---- 行组 8：电话 ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("电话:"), gbc);
        phoneField = new JTextField(15); phoneField.setFont(font);
        gbc.gridx = 1; panel.add(phoneField, gbc);

        // ---- 行组 9：邮箱 ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("邮箱:"), gbc);
        emailField = new JTextField(15); emailField.setFont(font);
        gbc.gridx = 1; panel.add(emailField, gbc);

        // ---- 行组 10：城市 ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("城市:"), gbc);
        cityField = new JTextField(15); cityField.setFont(font);
        gbc.gridx = 1; panel.add(cityField, gbc);

        // ---- 行组 11：职业 ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("职业:"), gbc);
        occupationField = new JTextField(15); occupationField.setFont(font);
        gbc.gridx = 1; panel.add(occupationField, gbc);

        // ---- 行组 12：爱好 ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("爱好:"), gbc);
        hobbyField = new JTextField(15); hobbyField.setFont(font);
        gbc.gridx = 1; panel.add(hobbyField, gbc);

        // ---- 行组 13：自我介绍（多行文本域外包滚动条，防止文本打爆溢出窗口） ----
        gbc.gridy = y++; gbc.gridx = 0; panel.add(new JLabel("自我介绍:"), gbc);
        introArea = new JTextArea(3, 15); // 开辟 3 行高空间
        introArea.setFont(font);
        introArea.setLineWrap(true); // 激活核心的自动折行功能
        gbc.gridx = 1;
        panel.add(new JScrollPane(introArea), gbc); // 套入 JScrollPane 滚动壳子

        // ==================== 底部动作按钮排盘 (FlowLayout) ====================
        JPanel btnPanel = new JPanel(new FlowLayout());
        btnPanel.setBackground(new Color(255, 240, 245)); // 底色交融

        // 定制扁平化高贵的“保存”动作按钮皮肤
        JButton saveBtn = new JButton("保存");
        saveBtn.setFont(new Font("微软雅黑", Font.BOLD, 14));
        saveBtn.setBackground(new Color(220, 50, 100)); // 玫瑰主调红
        saveBtn.setForeground(Color.WHITE);
        saveBtn.setFocusPainted(false);
        saveBtn.setOpaque(true);
        saveBtn.setContentAreaFilled(true);
        saveBtn.setBorderPainted(false); // 丢弃 Windows 传统丑边框

        // 定制扁平化内敛的“取消”动作按钮皮肤
        JButton cancelBtn = new JButton("取消");
        cancelBtn.setFont(new Font("微软雅黑", Font.BOLD, 14));
        cancelBtn.setBackground(Color.LIGHT_GRAY); // 浅灰色拉开视觉优先次序
        cancelBtn.setForeground(Color.WHITE);
        cancelBtn.setFocusPainted(false);
        cancelBtn.setOpaque(true);
        cancelBtn.setContentAreaFilled(true);
        cancelBtn.setBorderPainted(false);

        btnPanel.add(saveBtn);
        btnPanel.add(cancelBtn);

        // 按钮行在大网格中合体平铺：占满全行（跨两列）
        gbc.gridy = y++;
        gbc.gridx = 0;
        gbc.gridwidth = 2; // 组件横向跨两列合并展示
        panel.add(btnPanel, gbc);

        // ==================== 事件联动注册 ====================
        saveBtn.addActionListener(e -> saveProfile()); // 触发数据打包发送并关闭
        cancelBtn.addActionListener(e -> dispose());     // 点击直接优雅地释放销毁当前资料弹窗

        add(panel); // 将总装大面板填塞进 JDialog 视窗底座中
    }

    /**
     * 核心解包回显引擎：将服务器传过来的、利用数据库拉出来的 15 列级大长串字符按索引剥离，并精准倒填给对应的组件输入框
     * @param data 服务器反序列化推过来的初始档案字符串流
     */
    private void loadData(String data) {
        // 根据约定的自研大段双冒号 "::" 切割符拆分成纯数据项数组
        String[] parts = data.split("::");

        // 严格边界校验：确保数据库捞上来的字段数切开后完全能够匹配我们规定的 15 项核心维度的跨度
        if (parts.length >= 15) {
            // parts[0]:用户ID, parts[1]:用户名（这两个涉及主键和关键账号安全，界面不提供修改回显修改）
            nicknameField.setText(parts[2]);      // 回填：个人昵称
            genderCombo.setSelectedItem(parts[3]); // 回填下拉框：当前性别（M/F）
            ageField.setText(parts[4]);           // 回填：年龄

            // 针对多字段的灵活索引映射提取：
            heightField.setText(parts[11]);       // 映射回填第 12 个字段：身高(cm)
            educationField.setText(parts[12]);    // 映射回填第 13 个字段：学历
            salaryField.setText(parts[13]);       // 映射回填第 14 个字段：月薪

            // 下拉框状态还原：数据库若为 "1" 代表已定居，下拉框切到索引 1（“是”），否则切到 0（“否”）
            settledCombo.setSelectedIndex("1".equals(parts[14]) ? 1 : 0);

            phoneField.setText(parts[5]);         // 回填：电话
            emailField.setText(parts[6]);         // 回填：邮箱
            cityField.setText(parts[7]);          // 回填：常驻寻缘城市
            occupationField.setText(parts[8]);    // 回填：当前职业
            hobbyField.setText(parts[9]);         // 回填：个人爱好
            introArea.setText(parts[10]);         // 回填多行文本域：表白宣言/自我介绍
        }
    }

    /**
     * 核心序列化打包发送业务：把用户在界面上疯狂打字填好的 13 大核心数据重新组合成特定紧凑字符流，通知服务器更新
     */
    private void saveProfile() {
        /*
         * 自研紧凑型轻量化多段编解码协议（多段串序列化）
         * 抓取所有输入项，用双冒号 "::" 暴力缝合为一个长字符串流。
         * 拼出的格式形如: "张三::M::24::138xxx::zs@qq.com::郑州::程序员::运动::你好::175::本科::9000::1"
         * 极大缩减了数据在物理套接字网卡缓冲区内的体积，传输极其迅速。
         */
        String profileData = nicknameField.getText() + "::" + genderCombo.getSelectedItem() + "::"
                + ageField.getText() + "::" + phoneField.getText() + "::" + emailField.getText() + "::"
                + cityField.getText() + "::" + occupationField.getText() + "::" + hobbyField.getText() + "::"
                + introArea.getText() + "::" + heightField.getText() + "::" + educationField.getText() + "::"
                + salaryField.getText() + "::" + (settledCombo.getSelectedIndex() == 1 ? "1" : "0");

        // 组装统一的消息包：协议更新指令规定为：Message.PROTO_UPDATE_PROFILE
        Message msg = new Message(Message.PROTO_UPDATE_PROFILE, userId, 0, profileData);

        clientSocket.sendMessage(msg); // 序列化强行冲入 Socket 管道发射给婚恋服务器

        // 弹出极具仪式感的友好气泡成功提示
        JOptionPane.showMessageDialog(this, "资料已更新");

        dispose(); // 成功后顺手卸载销毁当前模态弹窗，把主控制权重新还给身后的主界面大厅
    }
}