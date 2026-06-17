package client;

import model.Message;

import javax.swing.*;
import java.awt.*;


/**
 * 线上婚恋交友系统 - 动态广场面板
 * * 功能描述：
 * 嵌入在大厅主界面中的卡片页。用户可以在此自由撰写并发布表白或个人动态，
 * 实时浏览全网其他用户分享的生活点滴。支持动态异步刷新、
 * 智能记忆滚动条位置（防止渲染时列表突兀闪烁、错位）以及红粉色高亮标记“已赞”状态等优秀的前端体验设计。
 */
public class PostFeedPanel extends JPanel {
    // ---- 后台依赖与全局凭证 ----
    private ClientSocket clientSocket; // 客户端网络长连接套接字句柄
    private int userId;                // 当前登录用户的唯一主键 ID

    // ---- UI 核心组件布局 ----
    private JPanel postListPanel;      // 动态卡片容器：采用 BoxLayout 垂直整齐平铺全网的朋友圈卡片
    private JScrollPane scrollPane;    // 滚动面板壳子：当朋友圈非常多时提供纵向滚动支持
    private JTextArea postInput;       // 多行文本域：供用户输入要发布的脱单告白或心情
    private JButton postBtn;           // “发布动态”触发按钮
    private JButton refreshBtn;        // “刷新”动作按钮
    private int currentPage = 1;       // 分页计数器（预留，默认拉取第 1 页）

    /**
     * 动态广场面板构造函数
     * @param clientSocket 网络套接字枢纽
     * @param userId 当前用户Session ID
     */
    public PostFeedPanel(ClientSocket clientSocket, int userId) {
        this.clientSocket = clientSocket;
        this.userId = userId;

        setLayout(new BorderLayout()); // 采用标准边界布局
        setBackground(new Color(255, 248, 250)); // 设置粉白相间的温馨交友底色

        initUI(); // 渲染构建视图层次
    }

    /**
     * 编排布局：北部输入发帖区 + 中央内容滚动卡片流
     */
    private void initUI() {
        // ==================== 1. 构建顶部发帖框容器 (NORTH) ====================
        JPanel topPanel = new JPanel(new BorderLayout(5, 5)); // 边界布局，组件间距 5 像素
        topPanel.setBackground(new Color(255, 240, 245)); // 淡粉色背景
        topPanel.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5)); // 设置 5 像素内边距

        // 多行文本域初始化
        postInput = new JTextArea(3, 40); // 默认占 3 行高，40 列宽
        postInput.setFont(new Font("微软雅黑", Font.PLAIN, 14));
        postInput.setLineWrap(true); // ⭐开启自动换行功能，防止文字打得太多时向右无限无限延伸
        postInput.setBorder(BorderFactory.createTitledBorder("写点什么呢...")); // 带文字的凹陷小边框

        // 按钮控制小盘
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT)); // 按钮右对齐
        btnPanel.setBackground(new Color(255, 240, 245));

        // “发布动态”玫瑰红主按钮样式定制
        postBtn = new JButton("发布动态");
        postBtn.setFont(new Font("微软雅黑", Font.BOLD, 14));
        postBtn.setBackground(new Color(220, 50, 100)); // 经典浪漫深粉
        postBtn.setForeground(Color.WHITE); // 纯白字
        postBtn.setFocusPainted(false);      // 去除原生的虚线焦点边框
        postBtn.setOpaque(true);
        postBtn.setContentAreaFilled(true);
        postBtn.setBorderPainted(false);     // 剔除机械的原生凸起外框

        // “刷新”按钮样式定制（用较浅的浅粉色拉开主次视觉）
        refreshBtn = new JButton("刷新");
        refreshBtn.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        refreshBtn.setBackground(new Color(255, 150, 180));
        refreshBtn.setForeground(Color.WHITE);
        refreshBtn.setFocusPainted(false);
        refreshBtn.setOpaque(true);
        refreshBtn.setContentAreaFilled(true);
        refreshBtn.setBorderPainted(false);

        // 组件层层叠加组装
        btnPanel.add(refreshBtn);
        btnPanel.add(postBtn);
        topPanel.add(postInput, BorderLayout.CENTER); // 输入框占据大部分中间位置
        topPanel.add(btnPanel, BorderLayout.SOUTH);   // 动作按钮贴在输入区域下方

        // ==================== 2. 构建下部动态广场陈列流 (CENTER) ====================
        postListPanel = new JPanel();
        postListPanel.setLayout(new BoxLayout(postListPanel, BoxLayout.Y_AXIS)); // 卡片单列纵向无限往下堆叠
        postListPanel.setBackground(new Color(255, 248, 250));

        // 将动态大盘塞入带有滚动条的外壳中
        scrollPane = new JScrollPane(postListPanel);
        scrollPane.setBorder(BorderFactory.createTitledBorder("动态广场")); // 带上醒目的模块标题

        // 合并大布局
        add(topPanel, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);

        // ==================== 3. 动作事件监听器绑定 ====================
        postBtn.addActionListener(e -> createPost());     // 触发发帖逻辑
        refreshBtn.addActionListener(e -> refreshPosts()); // 触发向服务器索要最新广场包逻辑
    }

    /**
     * 读取发帖内容，封装协议包发送
     */
    private void createPost() {
        String content = postInput.getText().trim(); // 获取用户写的心情并剔除首尾空白
        if (content.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请输入内容"); // 拦截防御空文字
            return;
        }

        // 实例化发帖请求包：协议暗号为 Message.PROTO_CREATE_POST，带上当前用户 ID 和文字正文
        Message msg = new Message(Message.PROTO_CREATE_POST, userId, 0, content);
        clientSocket.sendMessage(msg); // 序列化冲入网络管道

        postInput.setText(""); // 顺利发送后立即将输入框清空
        JOptionPane.showMessageDialog(this, "动态已发布");

        refreshPosts(); // 自动调用一次刷新
    }

    /**
     * 主动向服务器索取最新、最及时的全网朋友圈动态包
     */
    public void refreshPosts() {
        currentPage = 1; // 回滚到第 1 页
        // 组装索要动态请求，由于没有正文，将页码 "1" 作为 content 传递告诉服务器
        Message msg = new Message(Message.PROTO_POST_LIST, userId, 0, String.valueOf(currentPage));
        clientSocket.sendMessage(msg); // 发射请求
    }

    /**
     * 核心解包引擎：解析服务器下发的复杂双重分隔符大文本，动态构建整个朋友圈
     * @param data 服务器下发的朋友圈多段融合串（形如: "状态码||帖子1数据;;帖子2数据"）
     */
    public void updatePostList(String data) {
        // 【前端视觉体验优化关键点一】：
        // 瞬间捕获并记录当前用户正在浏览时，滚动条所在的精准像素垂直高度位置（Value值）
        JScrollBar verticalScrollBar = scrollPane.getVerticalScrollBar();
        int scrollValue = verticalScrollBar.getValue();

        postListPanel.removeAll(); // 彻底洗掉老旧的历史朋友圈卡片，开始重绘

        // 边界防御：如果无动态或协议头错乱，提示暂无
        if (data == null || data.isEmpty() || !data.contains("||")) {
            postListPanel.add(new JLabel("暂无动态"));
            postListPanel.revalidate(); postListPanel.repaint();
            return;
        }

        // 1. 依据双竖线 "\\|\\|" 进行首级拆分，把服务器可能带过来的附加状态（如成功标识）与真正的帖子主体内容数据彻底隔开
        String[] parts = data.split("\\|\\|", 2);
        String postsData = parts.length > 1 ? parts[1] : ""; // 提取出纯粹的帖子集合长文本
        if (postsData.isEmpty()) {
            postListPanel.add(new JLabel("暂无动态"));
            postListPanel.revalidate(); postListPanel.repaint();
            return;
        }

        // 2. 依据大分隔符 ";;" 将所有的独立帖子切割转换成一个一个的帖子短数据串
        String[] posts = postsData.split(";;");
        for (String post : posts) {
            if (post.trim().isEmpty()) continue;

            // 3. 依据小分隔符 "::" 切割解析出单个帖子底层的各维数据字段（包含发布人昵称、年龄、赞数等）
            String[] fields = post.split("::");
            if (fields.length >= 10) {

                // ================= 【核心业务线合并点】 =================
                // 4. 读取协议：解析服务端塞入的第 11 个参数字段 (数组索引为 10)
                // 含义：服务端会反查当前用户是否给这个帖子点过赞，点过下发 "1"，没点过下发 "0"
                boolean hasLiked = fields.length > 10 && "1".equals(fields[10]);

                // 5. 调用工厂方法，把解析得到的属性数组和是否点赞的布尔标记同步灌入卡片引擎
                JPanel card = createPostCard(fields, hasLiked);
                // =======================================================

                postListPanel.add(card); // 将精美的朋友圈卡片贴进大盘
                postListPanel.add(Box.createVerticalStrut(5)); // 卡片之间空出 5 像素的微弱间距拉开层次
            }
        }

        // 强行刷新容器
        postListPanel.revalidate();
        postListPanel.repaint();

        // 【前端视觉体验优化关键点二】：
        //  经典 Swing 并发渲染补丁：必须采用 SwingUtilities.invokeLater()。
        // 原因：上面的 removeAll() 和 add(card) 只是对内存中的渲染树进行了修改，Swing 线程对卡片的高度进行排版计算是异步的。
        // 如果这里直接执行 setValue(scrollValue)，此时组件还没拉伸开，滚动条根本没延伸，设置位置就会失效，页面会瞬间诡异地跳跃回顶部。
        // 用 invokeLater 包装，强制命令代码在 Swing 彻底完成绘制排版、算完高度后的下一帧再执行，完美回填老位置，画面稳如泰山，绝不跳动！
        SwingUtilities.invokeLater(() -> {
            verticalScrollBar.setValue(scrollValue);
        });
    }

    /**
     * 朋友圈卡片动态渲染工厂：将一个帖子数据碎片精雕细琢成白色的高逼格社交卡片面板
     * @param fields 帖子细分属性拆解数组
     * @param hasLiked 当前看帖的用户自己到底有没有赞过这个帖子
     */
    private JPanel createPostCard(String[] fields, boolean hasLiked) {
        JPanel card = new JPanel(new BorderLayout(5, 5)); // 内部采用边界布局，组件空隙 5
        // 复合边框：外围是粉色带透明度的浅色线条，内层是 8 像素的空白留边
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(220, 50, 100, 50)),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        card.setBackground(Color.WHITE); // 白色精致卡片底色

        // 解构帖子协议数组项
        String postId = fields[0];       // 帖子主键 ID
        String authorId = fields[1];     // 发帖人的用户 ID
        String nickname = fields[2];     // 发帖人昵称
        String gender = fields[3];       // 发帖人性别
        String age = fields[4];          // 发帖人年龄
        String content = fields[5];       // 帖子正文心情
        String likeCount = fields[7];    // 该帖子累计斩获的点赞数
        String commentCount = fields[8]; // 该帖子累计得到的评论数

        // 【名片头部 (NORTH)】：显示高亮的玫瑰红发布人特征标签
        JLabel header = new JLabel(nickname + " (" + gender + ", " + age + "岁)");
        header.setFont(new Font("微软雅黑", Font.BOLD, 14));
        header.setForeground(new Color(220, 50, 100));

        // 【名片中部 (CENTER)】：用不可编辑的 JTextArea 优雅展示脱单文本，防止被用户手滑直接打字改掉
        JTextArea contentArea = new JTextArea(content);
        contentArea.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        contentArea.setEditable(false); // 设为只读
        contentArea.setLineWrap(true);  // 心情文本过长时允许在卡片内部自动折行
        contentArea.setBackground(Color.WHITE);
        contentArea.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0)); // 上下留出微弱呼吸内边距

        // 【名片底部交互操作栏 (SOUTH)】：放置点赞、评论按钮集群
        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0)); // 左对齐，组件横间距10像素
        actionPanel.setBackground(Color.WHITE);

        // ================= 【点赞状态双显样式】 =================
        // 根据 hasLiked 的布尔值状态，动态拼装出带有不同视觉暗示的按钮文字与心形图标
        String likeText = (hasLiked ? "❤️ 已赞 (" : "🤍 赞 (") + likeCount + ")";
        JButton likeBtn = new JButton(likeText);

        if (hasLiked) {
            likeBtn.setForeground(new Color(220, 50, 100)); // 如果我已经给它点过赞了，按钮文字高亮喷涂为粉红色
            likeBtn.setFont(new Font("微软雅黑", Font.BOLD, 12)); // 字体加粗表示强调
        } else {
            likeBtn.setForeground(Color.DARK_GRAY); // 如果我还没赞过，显示中规中矩的深灰色白心
            likeBtn.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        }

        // 点赞按钮事件监听：点击直接把当前的帖子 ID 发射给服务器，服务器做点赞/取消赞的碰撞反转
        likeBtn.addActionListener(e -> {
            Message msg = new Message(Message.PROTO_LIKE_POST, userId, 0, postId);
            clientSocket.sendMessage(msg);
        });

        // 评论按钮：点击一键激活标准的 Swing 对话输入框输入文本
        JButton commentBtn = new JButton("评论 (" + commentCount + ")");
        commentBtn.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        int pId = Integer.parseInt(postId); // 转型
        commentBtn.addActionListener(e -> {
            // 一键阻断弹窗，供用户极速输入评论文本
            String c = JOptionPane.showInputDialog(card, "输入评论:");
            if (c != null && !c.trim().isEmpty()) {
                // 自研紧凑协议拼接：用双冒号拼成 "帖子ID::评论正文"，打包发射给服务器入库
                Message msg = new Message(Message.PROTO_COMMENT_POST, userId, 0, pId + "::" + c.trim());
                clientSocket.sendMessage(msg);
            }
        });

        // “查看评论”功能：点击直接问服务器索要这个帖子的评论集合
        JButton viewCommentsBtn = new JButton("查看评论");
        viewCommentsBtn.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        viewCommentsBtn.addActionListener(e -> {
            Message msg = new Message(Message.PROTO_COMMENT_LIST, userId, 0, postId);
            clientSocket.sendMessage(msg);
        });

        // 按钮集结组装
        actionPanel.add(likeBtn);
        actionPanel.add(commentBtn);
        actionPanel.add(viewCommentsBtn);

        // 卡片总装配
        card.add(header, BorderLayout.NORTH);
        card.add(contentArea, BorderLayout.CENTER);
        card.add(actionPanel, BorderLayout.SOUTH);

        return card;
    }

    /**
     * 接管并解包服务器返回的针对某一贴的所有历史评论大长流，以干净的信息框列举查阅
     * @param data 来自网络的评论多段串（格式如: 评论1ID::用户ID::评论人昵称::正文;;评论2数据...）
     */
    public void showComments(String data) {
        if (data == null || data.isEmpty()) {
            JOptionPane.showMessageDialog(this, "暂无评论");
            return;
        }
        // 使用 StringBuilder 高效循环拼接多行阅档报告文本
        StringBuilder sb = new StringBuilder("评论列表:\n");
        // ";;" 切割单句评论项
        String[] comments = data.split(";;");
        for (String c : comments) {
            if (c.trim().isEmpty()) continue;
            // "::" 提取细节属性
            String[] parts = c.split("::");
            if (parts.length >= 4) {
                // 拼接形如 "小红: 这个小哥哥太帅了！\n" 的评论流
                sb.append(parts[2]).append(": ").append(parts[3]).append("\n");
            }
        }
        JOptionPane.showMessageDialog(this, sb.toString(), "评论", JOptionPane.INFORMATION_MESSAGE);
    }
}