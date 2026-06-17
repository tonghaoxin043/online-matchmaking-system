package client;

import model.Message;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * 线上婚恋交友系统 - 好友筛选主面板
 * * 功能描述：
 * 嵌入在主界面中的一个核心标签页。用户可以通过选择性别、年龄区间、身高、学历、薪资、城市等维度，
 * 动态向服务器发起检索。后台异步返回匹配的用户数据流后，该面板会将其解析并实时渲染成一个个精美的“相亲名片卡”。
 * 支持名片悬停变色、一键唤起专属聊天、一键查看用户全面档案等功能。
 */
public class FilterPanel extends JPanel {
    // ---- 依赖属性 ----
    private ClientSocket clientSocket; // 客户端网络 Socket 套接字引用
    private int userId;                // 当前登录用户的个人 ID
    private String userNickname;       // 当前登录用户的个人昵称

    // ---- UI 表单输入组件 ----
    private JTextField minAgeField, maxAgeField;       // 年龄上限与下限输入框
    private JTextField minHeightField, maxHeightField; // 身高上限与下限输入框
    private JTextField minSalaryField;                 // 最低期望月薪输入框
    private JComboBox<String> genderCombo;             // 性别下拉选择框（不限/男/女）
    private JComboBox<String> educationCombo;          // 最高学历下拉选择框
    private JComboBox<String> settledCombo;            // 目标城市是否已定居下拉框
    private JTextField cityField;                      // 寻缘目标城市输入框
    private JButton searchBtn, resetBtn;               // “搜索”与“重置”功能按钮

    // ---- 结果动态展示组件 ----
    private JPanel resultPanel;                        // 结果容器面板：采用 BoxLayout 纵向整齐堆叠多个用户名片卡
    private JScrollPane scrollPane;                    // 滚动外壳：当搜索到的对象过多时，提供纵向滚动条

    /**
     * 筛选面板构造函数
     * @param clientSocket 客户端网络枢纽
     * @param userId 当前用户ID
     * @param userNickname 当前用户昵称
     */
    public FilterPanel(ClientSocket clientSocket, int userId, String userNickname) {
        this.clientSocket = clientSocket;
        this.userId = userId;
        this.userNickname = userNickname;

        // 采用边界布局 BorderLayout，组件间距横向0，纵向10像素
        setLayout(new BorderLayout(0, 10));
        // 设置温馨的淡粉/背景底色
        setBackground(new Color(255, 248, 250));

        // 初始化界面
        initUI();
    }

    /**
     * 初始化界面骨架布局与组件绑定
     */
    private void initUI() {
        // 1. 动态构建上方的“筛选表单表盘”
        JPanel filterForm = createFilterForm();

        // 2. 初始化下方的“搜索结果集合”面板
        resultPanel = new JPanel();
        // 设置为从上到下按 Y 轴垂直单列平铺的布局模式（非常适合做列表流）
        resultPanel.setLayout(new BoxLayout(resultPanel, BoxLayout.Y_AXIS));
        resultPanel.setBackground(new Color(255, 248, 250));

        // 将结果面板装入滚动条面板中
        scrollPane = new JScrollPane(resultPanel);
        // 为结果列表设置 2 像素宽的深粉色浪漫线框，并带上“搜索结果”标题
        scrollPane.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(220, 50, 100), 2), "搜索结果"));
        // 确保滚动区域的底色也保持视觉一致
        scrollPane.getViewport().setBackground(new Color(255, 248, 250));

        // 3. 页面大合体：表单丢在最上方（NORTH），结果滚动列表占满核心中央区域（CENTER）
        add(filterForm, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);

        // 4. 绑定按钮事件驱动逻辑
        searchBtn.addActionListener(e -> doFilter());     // 触发多条件组合查询
        resetBtn.addActionListener(e -> resetFilters()); // 触发清空重置表单
    }

    /**
     * 构建组合条件筛选表单面板
     */
    private JPanel createFilterForm() {
        JPanel formPanel = new JPanel();
        // 表单内部采用纵向 BoxLayout，一行一行向下排布
        formPanel.setLayout(new BoxLayout(formPanel, BoxLayout.Y_AXIS));
        formPanel.setBackground(new Color(255, 240, 245)); // 暖色调卡片背景
        // 复合边框：外层是深粉色实线，内层是 15 像素的留白内边距
        formPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(220, 50, 100), 2),
                BorderFactory.createEmptyBorder(15, 15, 15, 15)));

        // --- 模块标题 ---
        JLabel titleLabel = new JLabel("🔍 筛选条件");
        titleLabel.setFont(new Font("微软雅黑", Font.BOLD, 16));
        titleLabel.setForeground(new Color(220, 50, 100)); // 主题深粉红
        titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT); // 左对齐
        formPanel.add(titleLabel);
        formPanel.add(Box.createVerticalStrut(15)); // 插入 15 像素的高垂直隐形弹簧，隔开标题与第一行

        // --- 第一行：性别、年龄区间 ---
        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 5)); // 流式布局左对齐，横间距15
        row1.setBackground(new Color(255, 240, 245));
        row1.setAlignmentX(Component.LEFT_ALIGNMENT);

        row1.add(createLabel("性别:"));
        genderCombo = new JComboBox<>(new String[]{"不限", "男", "女"});
        genderCombo.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        genderCombo.setPreferredSize(new Dimension(100, 30));
        row1.add(genderCombo);

        row1.add(createLabel("年龄:"));
        minAgeField = createTextField(60, "最小年龄");
        row1.add(minAgeField);
        row1.add(new JLabel("-"));
        maxAgeField = createTextField(60, "最大年龄");
        row1.add(maxAgeField);

        formPanel.add(row1);
        formPanel.add(Box.createVerticalStrut(10)); // 行间距

        // --- 第二行：身高范围、学历层级 ---
        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 5));
        row2.setBackground(new Color(255, 240, 245));
        row2.setAlignmentX(Component.LEFT_ALIGNMENT);

        row2.add(createLabel("身高(cm):"));
        minHeightField = createTextField(60, "最小身高");
        row2.add(minHeightField);
        row2.add(new JLabel("-"));
        maxHeightField = createTextField(60, "最大身高");
        row2.add(maxHeightField);

        row2.add(createLabel("学历:"));
        educationCombo = new JComboBox<>(new String[]{"不限", "初中", "高中", "中专", "大专", "本科", "硕士", "博士"});
        educationCombo.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        educationCombo.setPreferredSize(new Dimension(100, 30));
        row2.add(educationCombo);

        formPanel.add(row2);
        formPanel.add(Box.createVerticalStrut(10));

        // --- 第三行：月薪门槛、常驻城市、定居状况 ---
        JPanel row3 = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 5));
        row3.setBackground(new Color(255, 240, 245));
        row3.setAlignmentX(Component.LEFT_ALIGNMENT);

        row3.add(createLabel("月薪(元):"));
        minSalaryField = createTextField(100, "最低月薪");
        row3.add(minSalaryField);

        row3.add(createLabel("城市:"));
        cityField = createTextField(120, "所在城市");
        row3.add(cityField);

        row3.add(createLabel("定居:"));
        settledCombo = new JComboBox<>(new String[]{"不限", "否", "是"});
        settledCombo.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        settledCombo.setPreferredSize(new Dimension(100, 30));
        row3.add(settledCombo);

        formPanel.add(row3);
        formPanel.add(Box.createVerticalStrut(15));

        // --- 按钮行：重置与提交搜索（右对齐） ---
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnPanel.setBackground(new Color(255, 240, 245));
        btnPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        resetBtn = createButton("重置", Color.LIGHT_GRAY);
        searchBtn = createButton("搜索", new Color(220, 50, 100)); // 玫瑰红按钮

        btnPanel.add(resetBtn);
        btnPanel.add(searchBtn);
        formPanel.add(btnPanel);

        return formPanel;
    }

    /**
     * 工厂方法：快速生成统一样式的标签文本
     */
    private JLabel createLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        return label;
    }

    /**
     * 工厂方法：快速生成带悬停气泡提示的文本框
     */
    private JTextField createTextField(int width, String tooltip) {
        JTextField field = new JTextField();
        field.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        field.setPreferredSize(new Dimension(width, 30));
        field.setToolTipText(tooltip); // 设置鼠标悬停在框上时的气泡小字提示
        return field;
    }

    /**
     * 工厂方法：精细化定制无边框的现代感按钮
     */
    private JButton createButton(String text, Color bgColor) {
        JButton button = new JButton(text);
        button.setFont(new Font("微软雅黑", Font.BOLD, 14));
        button.setBackground(bgColor);
        button.setForeground(Color.WHITE); // 白字
        button.setFocusPainted(false);      // 移除点击时的虚线框
        button.setOpaque(true);             // 确保背景颜色不透明，能渲染出来
        button.setContentAreaFilled(true);  // 填充内容区域
        button.setBorderPainted(false);     // 去除生硬的原生突起边框
        button.setPreferredSize(new Dimension(90, 32));
        return button;
    }

    /**
     * 触发重置：将所有筛选输入项回滚初始状态，并彻底洗掉结果面板上的历史记录
     */
    private void resetFilters() {
        genderCombo.setSelectedIndex(0);    // 还原为“不限”
        minAgeField.setText("");
        maxAgeField.setText("");
        minHeightField.setText("");
        maxHeightField.setText("");
        educationCombo.setSelectedIndex(0); // 还原为“不限”
        minSalaryField.setText("");
        cityField.setText("");
        settledCombo.setSelectedIndex(0);   // 还原为“不限”

        resultPanel.removeAll(); // 洗干净历史匹配结果
        resultPanel.revalidate(); // 让 Swing 树重新计算布局
        resultPanel.repaint();    // 强行触发布局重绘更新
    }

    /**
     * 核心业务：抽取表单数据，按协议打包通信，发送给服务端
     */
    private void doFilter() {
        // 映射通信协议字段：男转成 'M'，女转成 'F'，不限转成空串
        String gender = genderCombo.getSelectedIndex() == 1 ? "M" : (genderCombo.getSelectedIndex() == 2 ? "F" : "");
        String minAge = minAgeField.getText().trim();
        String maxAge = maxAgeField.getText().trim();
        String minHeight = minHeightField.getText().trim();
        String maxHeight = maxHeightField.getText().trim();
        // 学历如果不限则为空字符串，否则提取选中值
        String education = educationCombo.getSelectedIndex() == 0 ? "" : educationCombo.getSelectedItem().toString();
        String minSalary = minSalaryField.getText().trim();
        String city = cityField.getText().trim();
        // 是否定居：是转成 '1'，否转成 '0'，不限转为空
        String settled = settledCombo.getSelectedIndex() == 2 ? "1" : (settledCombo.getSelectedIndex() == 1 ? "0" : "");

        /*
         * 核心设计精髓：自研数据序列化协议（网格多段串）
         * 将用户输入的 9 个条件，用双冒号 "::" 拼接成一个超级大长串。
         * 拼出的格式形如: "M::20::28::165::175::本科::8000::1::武汉"
         * 这样能极大压缩网络包的大小，降低对象传输的复杂度。
         */
        String data = gender + "::" + minAge + "::" + maxAge + "::" + minHeight + "::" + maxHeight + "::"
                + education + "::" + minSalary + "::" + settled + "::" + city;

        // 组装系统规定协议包，类型为：PROTO_FILTER_USERS
        Message msg = new Message(Message.PROTO_FILTER_USERS, userId, 0, data);
        // 通过 Socket 发射给婚恋服务器
        clientSocket.sendMessage(msg);
    }

    /**
     * 接收回调：接收服务器处理完毕分发回来的海量匹配用户结果文本，并在 UI 上渲染
     * @param data 服务器下发的多用户复合流文本（格式形如: 用户1数据;;用户2数据;;用户3数据 ）
     */
    public void updateResults(String data) {
        resultPanel.removeAll(); // 清理老卡片

        // 边界保护：若没有符合要求的单身青年，显示无结果提示
        if (data == null || data.isEmpty()) {
            JLabel noResult = new JLabel("未找到匹配用户", SwingConstants.CENTER);
            noResult.setFont(new Font("微软雅黑", Font.PLAIN, 14));
            noResult.setForeground(Color.GRAY);
            noResult.setAlignmentX(Component.CENTER_ALIGNMENT);
            resultPanel.add(noResult);

            resultPanel.revalidate();
            resultPanel.repaint();
            return;
        }

        // 1. 根据大分隔符 ";;" 拆分成一个一个的独立用户字符串
        String[] users = data.split(";;");
        for (String u : users) {
            if (u.trim().isEmpty()) continue; // 跳过死数据

            // 2. 根据小分隔符 "::" 解析该单身用户的 10 项核心维度的具体内容
            String[] parts = u.split("::");
            if (parts.length >= 10) {
                // 3. 核心工厂调用：将这堆字符串数组，丢给渲染引擎，拼装成精美的“相亲名片卡”组件
                JPanel card = createUserCard(parts);
                card.setAlignmentX(Component.LEFT_ALIGNMENT); // 左靠齐

                resultPanel.add(card); // 压入结果集合
                resultPanel.add(Box.createVerticalStrut(8)); // 卡片间距 8 像素，拉开呼吸感
            }
        }

        // 刷新容器，动态展现
        resultPanel.revalidate();
        resultPanel.repaint();
    }

    /**
     * 动态渲染引擎：将数据库捞上来的用户信息数组包装成一个圆润美观的白色 UI 卡片
     * @param parts 单个用户的细分资料数组
     */
    private JPanel createUserCard(String[] parts) {
        // 解构协议里的所有字段
        int targetId = Integer.parseInt(parts[0]);  // 相亲对象的用户ID
        String username = parts[1];                 // 用户名
        String nickname = parts[2];                 // 昵称
        String gender = parts[3];                   // 性别
        String age = parts[4];                      // 年龄
        String city = parts[5];                     // 常驻城市
        String height = parts[6];                   // 身高
        String education = parts[7];                // 学历
        String salary = parts[8];                   // 月收入
        String settled = parts[9];                  // 定居状态

        // 实例化名片主体（边界布局，带空隙间距）
        JPanel card = new JPanel(new BorderLayout(15, 10));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(220, 50, 100), 2), // 玫瑰红细线外边框
                BorderFactory.createEmptyBorder(15, 15, 15, 15)));          // 内部边缘留白
        card.setBackground(Color.WHITE); // 默认高雅洁净的白色底色
        // 强制约束最大高度为 150 像素，防止被拉伸变形
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 150));

        // 【左侧+中间区域】：采用 4行2列 的网格布局排列基本信息
        JPanel infoPanel = new JPanel(new GridLayout(4, 2, 10, 8)); // 纵向间距8，横向间距10
        infoPanel.setBackground(Color.WHITE);
        Font font = new Font("微软雅黑", Font.PLAIN, 13);

        infoPanel.add(createInfoLabel("昵称:", nickname, font));
        infoPanel.add(createInfoLabel("性别:", "M".equals(gender) ? " 男" : "👩 女", font));
        infoPanel.add(createInfoLabel("年龄:", age + "岁", font));
        infoPanel.add(createInfoLabel("城市:", city, font));
        infoPanel.add(createInfoLabel("身高:", height + "cm", font));
        infoPanel.add(createInfoLabel("学历:", education, font));
        infoPanel.add(createInfoLabel("月薪:", salary + "元", font));
        infoPanel.add(createInfoLabel("已定居:", "1".equals(settled) ? "✅ 是" : " 否", font));

        card.add(infoPanel, BorderLayout.CENTER); // 将网格信息贴在中间卡片

        // 【右侧区域】：操作交互栏，放置两个功能大按钮
        JPanel actionPanel = new JPanel();
        actionPanel.setLayout(new BoxLayout(actionPanel, BoxLayout.Y_AXIS)); // 垂直单列往下叠
        actionPanel.setBackground(Color.WHITE);
        actionPanel.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 0)); // 左边加内距隔开信息

        // 按钮一：点击直达线上秘密畅聊
        JButton chatBtn = createActionButton("💬 聊天", new Color(220, 50, 100));
        chatBtn.addActionListener(e -> {
            // 一键唤起专属于这两个单身男女的 ChatFrame 独立会话窗口
            ChatFrame cf = new ChatFrame(clientSocket, userId, userNickname, targetId, nickname);
            cf.setVisible(true);
        });

        // 按钮二：点击唤醒精细化个人名片档案弹窗
        JButton detailBtn = createActionButton("📋 详情", new Color(255, 100, 150));
        detailBtn.addActionListener(e -> {
            // 唤醒模态二级子弹窗
            showUserDetailDialog(targetId, nickname, username, gender, age, city, height, education, salary, settled);
        });

        actionPanel.add(chatBtn);
        actionPanel.add(Box.createVerticalStrut(8)); // 按钮间距微调
        actionPanel.add(detailBtn);

        card.add(actionPanel, BorderLayout.EAST); // 将操作栏贴在名片最右边

        // 添加鼠标动态悬停动效（MouseListener 适配器模式）
        card.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                // 当鼠标晃入当前相亲卡片时，立刻变为浅粉红色，产生强烈的网页端级点击悬浮感
                card.setBackground(new Color(255, 235, 242));
            }
            @Override
            public void mouseExited(MouseEvent e) {
                // 当鼠标移走时，恢复纯净的白色
                card.setBackground(Color.WHITE);
            }
        });

        return card;
    }

    /**
     * 工厂方法：生成网格内部资料标签
     */
    private JLabel createInfoLabel(String key, String value, Font font) {
        JLabel label = new JLabel(key + " " + value);
        label.setFont(font);
        return label;
    }

    /**
     * 工厂方法：生成名片右侧专属的功能大交互按钮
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
        button.setAlignmentX(Component.CENTER_ALIGNMENT); // 在 BoxLayout 中居中
        return button;
    }

    /**
     * 二级弹出大招：生成一个非阻塞的（MODELESS）全景资料审查卡对话框，提供更沉浸式的阅档
     */
    /**
     * 二级弹出：生成一个非阻塞的（MODELESS）全景资料审查卡对话框，提供更沉浸式的阅档
     */
    private void showUserDetailDialog(int targetId, String nickname, String username,
                                      String gender, String age, String city,
                                      String height, String education, String salary, String settled) {
        // 创建 JDialog 弹窗，依托于当前主框架
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "用户详细资料", Dialog.ModalityType.MODELESS);
        dialog.setSize(420, 380);
        dialog.setLocationRelativeTo(this); // 居中于当前筛选面板

        // 弹窗主承载容器
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(new Color(255, 240, 245));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        // 弹窗头：大字显示用户昵称
        JLabel title = new JLabel("👤 " + nickname, SwingConstants.CENTER);
        title.setFont(new Font("微软雅黑", Font.BOLD, 18));
        title.setForeground(new Color(220, 50, 100));
        panel.add(title, BorderLayout.NORTH);

        // 弹窗中段：全量的表格形式列举各项私密脱单数据
        JPanel infoPanel = new JPanel(new GridLayout(0, 2, 10, 10)); // 自动计算行数的双列网格
        infoPanel.setBackground(new Color(255, 240, 245));
        Font font = new Font("微软雅黑", Font.PLAIN, 14);

        infoPanel.add(new JLabel("用户名:")); infoPanel.add(new JLabel(username));
        infoPanel.add(new JLabel("昵称:")); infoPanel.add(new JLabel(nickname));
        infoPanel.add(new JLabel("性别:")); infoPanel.add(new JLabel("M".equals(gender) ? "男" : "女"));
        infoPanel.add(new JLabel("年龄:")); infoPanel.add(new JLabel(age + "岁"));
        infoPanel.add(new JLabel("城市:")); infoPanel.add(new JLabel(city));
        infoPanel.add(new JLabel("身高:")); infoPanel.add(new JLabel(height + "cm"));
        infoPanel.add(new JLabel("学历:")); infoPanel.add(new JLabel(education));
        infoPanel.add(new JLabel("月薪:")); infoPanel.add(new JLabel(salary + "元"));
        infoPanel.add(new JLabel("已定居:")); infoPanel.add(new JLabel("1".equals(settled) ? "是" : "否"));

        // 弹窗底段：控制按钮区域
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 5));
        btnPanel.setBackground(new Color(255, 240, 245));

        // 对话框中的直连聊天按钮
        JButton chatBtn = new JButton("发起聊天");
        chatBtn.setFont(new Font("微软雅黑", Font.BOLD, 14));
        chatBtn.setBackground(new Color(220, 50, 100));
        chatBtn.setForeground(Color.WHITE);
        chatBtn.setFocusPainted(false);
        chatBtn.setOpaque(true);
        chatBtn.setContentAreaFilled(true);
        chatBtn.setBorderPainted(false);
        chatBtn.addActionListener(e -> {
            // 点击后，同样调起聊天窗口，并顺手关掉当前详细资料弹窗
            ChatFrame cf = new ChatFrame(clientSocket, userId, userNickname, targetId, nickname);
            cf.setVisible(true);
            dialog.dispose(); // 销毁资料框
        });

        // 退出弹窗按钮
        JButton closeBtn = new JButton("关闭");
        closeBtn.setFont(new Font("微软雅黑", Font.BOLD, 14));
        closeBtn.setBackground(Color.LIGHT_GRAY);
        closeBtn.setForeground(Color.WHITE);
        closeBtn.setFocusPainted(false);
        closeBtn.setOpaque(true);
        closeBtn.setContentAreaFilled(true);
        closeBtn.setBorderPainted(false);
        closeBtn.addActionListener(e -> dialog.dispose()); // 点击销毁弹窗

        btnPanel.add(chatBtn);
        btnPanel.add(closeBtn);

        // 拼装大容器
        panel.add(infoPanel, BorderLayout.CENTER);
        panel.add(btnPanel, BorderLayout.SOUTH);

        dialog.add(panel);
        dialog.setVisible(true); // 让弹窗浮现
    }
}