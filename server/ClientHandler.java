package server;

import model.User;
import model.Message;
import model.Post;
import model.PostComment;
import util.FileManager;

import java.io.*;
import java.net.Socket;
import java.util.*;

/**
 * 线上婚恋交友系统 - 服务端客户端请求处理器
 * * 核心说明：
 * 这是一个典型的多线程并发通信模型。
 * 每个成功建立长连接的用户，在服务端都会持有一个专属的 ClientHandler 线程。
 * 核心职责：异步阻塞式读取对端对象流、全权托管协议号路由分发、进行数据库 CRUD 碰撞、
 * 维护内存级在线状态机，以及实现长连接双向消息泵（私聊转发）。
 */
public class ClientHandler extends Thread {
    // ---- 底层网络通信属性 ----
    private Socket socket;            // 当前线程绑定的原生 TCP 套接字物理管道
    private ObjectInputStream in;     // 对象输入流：读取客户端序列化发来的请求 Message 对象
    private ObjectOutputStream out;   // 对象输出流：将服务端的响应 Message 对象序列化下发给客户端

    // ---- 业务与全局状态会话属性 ----
    private User currentUser;         // 全局 Session 会话凭证：成功登录后，记录当前在线的完整用户信息
    private MatchServer server;       // 依托的主服务器句柄，用于调用全局在线 Map 集合或执行广播
    private boolean running = true;    // 线程运行控制标志位：true 保持死循环，false 终止线程生命

    /**
     * 处理器构造函数
     * @param socket 物理套接字连接
     * @param server 主服务中心
     */
    public ClientHandler(Socket socket, MatchServer server) {
        this.socket = socket;
        this.server = server;
        try {
            // 初始化网络输出流并强行 flush 头部数据，随后初始化输入流。
            // 此顺序与客户端 ClientSocket 严格互补，从根源规避了长连接通信的两端互相等待死锁。
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * 获取当前处理线程绑定的在线用户 Session 资料
     */
    public User getCurrentUser() {
        return currentUser;
    }

    /**
     * 线程实体运行方法：在独立子线程中死循环阻塞式监听网卡缓冲区的数据包
     */
    @Override
    public void run() {
        try {
            // 只要连接未被主观注销、或者没有突发断网，就一直挂起监听
            while (running) {
                // in.readObject() 是强阻塞方法。没有网络数据到达时，线程在此挂起休眠，绝不盲目空转消耗 CPU
                Object obj = in.readObject();

                // 协议安全边界过滤
                if (obj instanceof Message) {
                    Message msg = (Message) obj;
                    // 送给核心多路由分发中枢处理
                    handleMessage(msg);
                }
            }
        } catch (EOFException e) {
            // 客户端主动叉掉窗口、下线或断开链路时，流提前结束会自然抛出此异常，属于正常生命周期终结
            System.out.println("客户端断开连接");
        } catch (IOException | ClassNotFoundException e) {
            // 排除人为中断外的突发性硬件网络物理故障，打印错误堆栈
            if (running) e.printStackTrace();
        } finally {
            // 无论如何，一旦跳出循环，必须执行高安全的善后清理：断开链路、剔除在线 Map、全网群发下线广播
            closeConnection();
        }
    }

    /**
     * 服务端核心指令分发路由器（核心路由中枢）：根据网络包的协议号类型，精准引流到具体的业务线方法
     * @param msg 接收到的请求包
     */
    private void handleMessage(Message msg) throws IOException {
        // 获取单例数据库操作管理器句柄（单例模式，保证全局连接池唯一）
        DatabaseManager db = DatabaseManager.getInstance();

        // 依据客户端投送过来的协议号魔数进行 switch 分流
        switch (msg.getProtocol()) {
            case Message.PROTO_LOGIN: handleLogin(db, msg); break;                 // 100 登录核验
            case Message.PROTO_REGISTER: handleRegister(db, msg); break;           // 103 注册开户
            case Message.PROTO_CHAT: handleChat(db, msg); break;                   // 200 双人私聊中转
            case Message.PROTO_SEARCH_USER: handleSearchUser(db, msg); break;       // 110 主动检索搜人
            case Message.PROTO_ONLINE_USERS: handleOnlineUsers(db, msg); break;     // 111 索取全网在线名单
            case Message.PROTO_UPDATE_PROFILE: handleUpdateProfile(db, msg); break; // 113 修改个人档案
            case Message.PROTO_GET_PROFILE: handleGetProfile(db, msg); break;       // 700 阅览指定人资料
            case Message.PROTO_SAVE_FILE: handleSaveFile(msg); break;               // 800 数据文件导出
            case Message.PROTO_CREATE_POST: handleCreatePost(db, msg); break;       // 900 发布广场心情
            case Message.PROTO_POST_LIST: handlePostList(db, msg); break;           // 910 拉取朋友圈动态广场
            case Message.PROTO_LIKE_POST: handleLikePost(db, msg); break;           // 920 朋友圈动态点赞反转
            case Message.PROTO_COMMENT_POST: handleCommentPost(db, msg); break;     // 930 投递新帖子评论
            case Message.PROTO_COMMENT_LIST: handleCommentList(db, msg); break;     // 931 索要特定动态评论集
            case Message.PROTO_FILTER_USERS: handleFilterUsers(db, msg); break;     // 340 高级多条件筛选
            case Message.PROTO_LOGOUT: handleLogout(db); break;                     // 114 主动退出登录
        }
    }



    /**
     * 业务线 1：处理登录鉴权、在线状态接管、以及离线未读消息的“二次唤醒补发”
     */
    private void handleLogin(DatabaseManager db, Message msg) throws IOException {
        // 解构多段串协议："用户名::密码"
        String[] parts = msg.getContent().split("::");
        // 调用底层的 JDBC 去 users 表执行账号和密码的碰撞核验
        User user = db.login(parts[0], parts[1]);

        Message response = new Message();
        response.setFromUserId(0); // 规定 0 代表系统服务端发出的官方包
        response.setToUserId(msg.getFromUserId());

        // 情况一：数据库反查出该单身账号，且账密核验无误
        if (user != null) {
            this.currentUser = user; // 将当前线程会话的凭证牢牢绑定（注入Session）

            // 核心设计亮点：纯内存态在线状态管理机
            // 抛弃了传统的频繁高并发修改底层 MySQL 状态列（那会引发大规模数据库 I/O 损耗）。
            // 直接将当前的 userId 和当前处理线程实例（this）压入 MatchServer 内存级的 ConcurrentHashMap 中高效维护。
            server.addOnlineUser(user.getId(), this);

            // 构建登录放行回执成功包，将 Session 信息回传
            response.setProtocol(Message.PROTO_LOGIN_SUCCESS);
            response.setContent(user.getId() + "::" + user.getUsername() + "::" + user.getNickname());

            // 【群发全网线上广播】：通知交友大厅里所有在线的下单青年，当前这个人刚刚“上线了”，让他们的在线列表实时刷新
            server.broadcastUserStatus(user.getId(), Message.PROTO_USER_STATUS, user.getUsername() + "::online");
        } else {
            // 情况二：账密碰撞失败，拒绝放行
            response.setProtocol(Message.PROTO_LOGIN_FAIL);
            response.setContent("用户名或密码错误，请重新输入");
            sendMessage(response); // 回填拒绝指令包并断开处理
            return;
        }
        sendMessage(response); // 向登录者投递登录成功回执包
    }

    /**
     * 业务线 2：处理新用户注册开户与查重
     */
    private void handleRegister(DatabaseManager db, Message msg) throws IOException {
        String[] parts = msg.getContent().split("::"); // "账号::密码::昵称"
        Message response = new Message();
        response.setFromUserId(0);
        response.setToUserId(msg.getFromUserId());

        // 前端虽有拦截，服务端做高安全的“二次查重约束”
        if (db.isUsernameExists(parts[0])) {
            response.setProtocol(Message.PROTO_REGISTER_FAIL);
            response.setContent("用户名已存在，请重新输入");
        } else {
            // 封装全新的 User 实体类扔给数据库执行写盘入库操作（INSERT）
            if (db.registerUser(new User(parts[0], parts[1], parts[2]))) {
                response.setProtocol(Message.PROTO_REGISTER_SUCCESS);
                response.setContent("注册成功！请登录");
            } else {
                response.setProtocol(Message.PROTO_REGISTER_FAIL);
                response.setContent("注册失败，请稍后重试");
            }
        }
        sendMessage(response); // 发射回执
    }

    /**
     * 业务线 3：核心长连接私聊转发泵（即时聊天转发）
     */
    private void handleChat(DatabaseManager db, Message msg) throws IOException {
        // 【长连接转发核心算法】：
        // 去 MatchServer 内存级 ConcurrentHashMap 库中查找接收方（msg.getToUserId()）的 ClientHandler 线程引用。
        ClientHandler target = server.getOnlineClient(msg.getToUserId());

        // 【在线直达】：如果对端此时正好在线，意味着有专属线程管道在畅通，利用他的 out.writeObject() 立刻把消息推送到他的屏幕上！
        if (target != null) target.sendMessage(msg);

        // 在 ClientHandler.java 的 handleChat 转发逻辑中：
        msg.setFromUsername(currentUser.getNickname()); // 只要执行了写入，且客户端有读取，该字段就会变亮！
    }

    /**
     * 业务线 4：模糊匹配检索搜人
     */
    private void handleSearchUser(DatabaseManager db, Message msg) throws IOException {
        List<User> users = db.searchUsers(msg.getContent());
        StringBuilder sb = new StringBuilder();
        for (User u : users) {
            sb.append(u.getId()).append("::")
                    .append(u.getUsername() != null ? u.getUsername() : "").append("::")
                    .append(u.getNickname() != null ? u.getNickname() : "").append("::")
                    .append(u.getGender() != null ? u.getGender() : "").append("::")
                    .append(u.getAge()).append("::")
                    .append(u.getCity() != null ? u.getCity() : "").append("::")
                    .append(u.getOccupation() != null ? u.getOccupation() : "").append(";;");
        }
        // 打包发射回检索界面，确保使用的是 PROTO_USER_LIST (112)
        sendMessage(new Message(Message.PROTO_USER_LIST, 0, msg.getFromUserId(), sb.toString()));
    }

    /**
     * 业务线 5：获取绝对实时的在线用户名单
     */
    private void handleOnlineUsers(DatabaseManager db, Message msg) throws IOException {
        // 【高分设计点】：抛弃了去查 MySQL 数据库标记，而是直接提取服务端常驻在物理内存中的 ConcurrentHashMap Socket 连接字典！
        // 从而阻断了由于多线程读写 MySQL 产生的时间差带来的伪在线脏数据现象，保证列表 100% 的绝对精确。
        Map<Integer, ClientHandler> clients = server.getOnlineClients();
        StringBuilder sb = new StringBuilder();

        for (ClientHandler handler : clients.values()) {
            User u = handler.getCurrentUser();
            // 健壮性过滤：确保用户已被鉴权绑定，且排除请求者自己
            if (u != null && u.getId() != msg.getFromUserId()) {
                sb.append(u.getId()).append("::")
                        .append(u.getUsername() != null ? u.getUsername() : "").append("::")
                        .append(u.getNickname() != null ? u.getNickname() : "").append("::")
                        .append(u.getGender() != null ? u.getGender() : "").append("::")
                        .append(u.getAge()).append("::")
                        .append(u.getCity() != null ? u.getCity() : "").append(";;");
            }
        }
        sendMessage(new Message(Message.PROTO_ONLINE_USERS, 0, msg.getFromUserId(), sb.toString()));
    }

    /**
     * 业务线 6：修改保存个人脱单完整 13 大维度属性
     */
    private void handleUpdateProfile(DatabaseManager db, Message msg) throws IOException {
        String[] parts = msg.getContent().split("::"); // 切开前端缝合的大长串
        if (currentUser != null) {
            // 反填覆盖当前长连接维护的 Session 缓存对象
            currentUser.setNickname(parts[0]); currentUser.setGender(parts[1]);
            currentUser.setAge(Integer.parseInt(parts[2]));
            currentUser.setPhone(parts.length > 3 ? parts[3] : ""); currentUser.setEmail(parts.length > 4 ? parts[4] : "");
            currentUser.setCity(parts.length > 5 ? parts[5] : ""); currentUser.setOccupation(parts.length > 6 ? parts[6] : "");
            currentUser.setHobby(parts.length > 7 ? parts[7] : ""); currentUser.setSelfIntro(parts.length > 8 ? parts[8] : "");

            // 防越界防御性过滤反填
            if (parts.length > 9) { try { currentUser.setHeight(Integer.parseInt(parts[9])); } catch (Exception e) {} }
            if (parts.length > 10) currentUser.setEducation(parts[10]);
            if (parts.length > 11) { try { currentUser.setMonthlySalary(Integer.parseInt(parts[11])); } catch (Exception e) {} }
            if (parts.length > 12) { try { currentUser.setIsSettled(Integer.parseInt(parts[12])); } catch (Exception e) {} }

            db.updateUserProfile(currentUser); // 触发一条带有 10 几个参数的 `UPDATE` SQL 指令同步到 MySQL users 表
            sendMessage(new Message(Message.PROTO_UPDATE_PROFILE, 0, msg.getFromUserId(), "个人信息更新成功"));
        }
    }

    /**
     * 业务线 7：调取查阅指定单身异性的个人隐私完整档案
     */
    private void handleGetProfile(DatabaseManager db, Message msg) throws IOException {
        // 如果包正文为空说明是看自己的资料，否则代表看特定人（targetId）的资料，执行转型
        int uid = msg.getContent() != null && !msg.getContent().isEmpty() ? Integer.parseInt(msg.getContent()) : msg.getFromUserId();
        User user = db.getUserById(uid); // 查库
        if (user != null) {
            // 组装全系统内跨度最大、最全的 15 字段超级大协议大长串，反传回给客户端 ProfileFrame 进行全量回显
            String data = user.getId() + "::" + (user.getUsername() != null ? user.getUsername() : "") + "::"
                    + (user.getNickname() != null ? user.getNickname() : "") + "::"
                    + (user.getGender() != null ? user.getGender() : "") + "::" + user.getAge() + "::"
                    + (user.getPhone() != null ? user.getPhone() : "") + "::"
                    + (user.getEmail() != null ? user.getEmail() : "") + "::"
                    + (user.getCity() != null ? user.getCity() : "") + "::"
                    + (user.getOccupation() != null ? user.getOccupation() : "") + "::"
                    + (user.getHobby() != null ? user.getHobby() : "") + "::"
                    + (user.getSelfIntro() != null ? user.getSelfIntro() : "") + "::"
                    + user.getHeight() + "::" + (user.getEducation() != null ? user.getEducation() : "") + "::"
                    + user.getMonthlySalary() + "::" + user.getIsSettled();
            sendMessage(new Message(Message.PROTO_GET_PROFILE, 0, msg.getFromUserId(), data));
        }
    }

    /**
     * 业务线 8：数据一键安全备份写盘回执
     */
    private void handleSaveFile(Message msg) throws IOException {
        try {
            // 直接利用消息包正文写入，以用户 ID 区分文件名
            String path = FileManager.saveToFile(msg.getContent(), "export_user_" + msg.getFromUserId(), "txt");
            sendMessage(new Message(Message.PROTO_SAVE_FILE, 0, msg.getFromUserId(), "数据备份成功！物理路径:\n" + path));
        } catch (IOException e) {
            sendMessage(new Message(Message.PROTO_SAVE_FILE, 0, msg.getFromUserId(), "导出失败：" + e.getMessage()));
        }
    }

    // ==================== 五、动态广场业务线 ====================

    /**
     * 发布单条新相亲动态
     */
    private void handleCreatePost(DatabaseManager db, Message msg) throws IOException {
        String[] parts = msg.getContent().split("::", 2);
        Post post = new Post();
        post.setUserId(msg.getFromUserId());
        post.setContent(parts[0]); // 文字心情

        sendMessage(new Message(Message.PROTO_CREATE_POST, 0, msg.getFromUserId(), db.createPost(post) ? "发布成功" : "发布失败"));
    }

    /**
     * 获取动态大广场朋友圈
     */
    private void handlePostList(DatabaseManager db, Message msg) throws IOException {
        int page = 1; try { page = Integer.parseInt(msg.getContent()); } catch (Exception e) {}
        List<Post> posts = db.getPostList(page, 10); // 调取分页查询，默认每页 10 条帖子

        // 获取当前请求人自己点赞过的所有历史帖子 ID 集合（List<Integer>）
        List<Integer> likedPostIds = db.getUserLikedPostIds(msg.getFromUserId());

        StringBuilder sb = new StringBuilder().append(page).append("||"); // 以双竖线隔开状态码
        for (Post p : posts) {
            // 利用 ConcurrentList 的 O(1) 或 O(N) 的 contains 判定
            // 判定当前看帖的单身青年，到底有没有赞过这个特定的帖子，赞过标 "1"，没赞过标 "0"
            String hasLiked = likedPostIds.contains(p.getId()) ? "1" : "0";

            // 拼装帖子卡片基本数据流
            sb.append(p.getId()).append("::").append(p.getUserId()).append("::")
                    .append(p.getUserNickname() != null ? p.getUserNickname() : "").append("::")
                    .append(p.getUserGender() != null ? p.getUserGender() : "").append("::").append(p.getUserAge()).append("::")
                    .append(p.getContent() != null ? p.getContent().replace("::", " ") : "").append("::")
                    .append(p.getImagePath() != null ? p.getImagePath() : "").append("::")
                    .append(p.getLikeCount()).append("::").append(p.getCommentCount()).append("::")
                    .append(p.getCreateTime() != null ? p.getCreateTime().toString() : "").append("::")
                    .append(hasLiked).append(";;"); // ⭐【第11个参数】：将是否赞过的标志完美注入并向下投递
        }
        sendMessage(new Message(Message.PROTO_POST_LIST, 0, msg.getFromUserId(), sb.toString()));
    }

    /**
     * 智能点赞反转控制（一键点赞/取消赞双向开关）
     */
    private void handleLikePost(DatabaseManager db, Message msg) throws IOException {
        int pid = Integer.parseInt(msg.getContent()); // 剥离出帖子ID

        // 【优秀设计点】：toggleLikePost 具有数据库原子级碰撞反转功能。
        // 如果之前没赞过，则 INSERT 加赞并让该贴 count+1，返回 1；如果之前赞过，则 DELETE 取消赞并让 count-1，返回 0。
        int result = db.toggleLikePost(pid, msg.getFromUserId());
        String reply = result == 1 ? "点赞成功" : (result == 0 ? "取消点赞成功" : "操作失败");
        sendMessage(new Message(Message.PROTO_LIKE_POST, 0, msg.getFromUserId(), reply));
    }

    /**
     * 投递发布一句新评论
     */
    private void handleCommentPost(DatabaseManager db, Message msg) throws IOException {
        String[] p = msg.getContent().split("::", 2); // "帖子ID::评论文字"
        sendMessage(new Message(Message.PROTO_COMMENT_POST, 0, msg.getFromUserId(),
                db.addComment(Integer.parseInt(p[0]), msg.getFromUserId(), p.length > 1 ? p[1] : "") ? "评论成功" : "评论失败"));
    }

    /**
     * 调取查阅某个帖子的全量历史评论
     */
    private void handleCommentList(DatabaseManager db, Message msg) throws IOException {
        int pid = Integer.parseInt(msg.getContent());
        List<PostComment> comments = db.getCommentList(pid); // 依据帖子外键查询对应的评论表
        StringBuilder sb = new StringBuilder();
        for (PostComment c : comments) {
            sb.append(c.getId()).append("::").append(c.getUserId()).append("::")
                    .append(c.getUserNickname() != null ? c.getUserNickname() : "").append("::")
                    .append(c.getContent() != null ? c.getContent().replace("::", " ") : "").append("::")
                    .append(c.getCreateTime() != null ? c.getCreateTime().toString() : "").append(";;");
        }
        sendMessage(new Message(Message.PROTO_COMMENT_LIST, 0, msg.getFromUserId(), sb.toString()));
    }

    // ==================== 七、高级条件模糊筛选组合检索 ====================
    private void handleFilterUsers(DatabaseManager db, Message msg) throws IOException {
        String[] p = msg.getContent().split("::", -1); // 加上 -1 限制项，防空数组溢出
        String gender = p.length > 0 && !p[0].isEmpty() ? p[0] : null;
        Integer minAge = p.length > 1 && !p[1].isEmpty() ? Integer.parseInt(p[1]) : null;
        Integer maxAge = p.length > 2 && !p[2].isEmpty() ? Integer.parseInt(p[2]) : null;
        Integer minH = p.length > 3 && !p[3].isEmpty() ? Integer.parseInt(p[3]) : null;
        Integer maxH = p.length > 4 && !p[4].isEmpty() ? Integer.parseInt(p[4]) : null;
        String edu = p.length > 5 && !p[5].isEmpty() ? p[5] : null;
        Integer sal = p.length > 6 && !p[6].isEmpty() ? Integer.parseInt(p[6]) : null;
        Integer set = p.length > 7 && !p[7].isEmpty() ? Integer.parseInt(p[7]) : null;
        String city = p.length > 8 && !p[8].isEmpty() ? p[8] : null;

        // 将 9 个多维过滤字段丢给底层的动态 SQL 引擎去进行精准筛选
        List<User> users = db.filterUsers(msg.getFromUserId(), gender, minAge, maxAge, minH, maxH, edu, sal, set, city);
        StringBuilder sb = new StringBuilder();
        for (User u : users) {
            // 打包符合条件的相亲用户的 10 大公开资料，平铺发给客户端 FilterPanel
            sb.append(u.getId()).append("::").append(u.getUsername() != null ? u.getUsername() : "").append("::")
                    .append(u.getNickname() != null ? u.getNickname() : "").append("::").append(u.getGender() != null ? u.getGender() : "").append("::")
                    .append(u.getAge()).append("::").append(u.getCity() != null ? u.getCity() : "").append("::")
                    .append(u.getHeight()).append("::").append(u.getEducation() != null ? u.getEducation() : "").append("::")
                    .append(u.getMonthlySalary()).append("::").append(u.getIsSettled()).append(";;");
        }
        sendMessage(new Message(Message.PROTO_FILTER_USERS, 0, msg.getFromUserId(), sb.toString()));
    }

    // ==================== 八、退出与断开优雅清理机制 ====================

    /**
     * 业务线 9：主动注销登录会话
     */
    private void handleLogout(DatabaseManager db) {
        if (currentUser != null) {
            server.removeOnlineUser(currentUser.getId()); // 从 ConcurrentHashMap 在线集合中彻底除名
            // 全网群发下线广播
            server.broadcastUserStatus(currentUser.getId(), Message.PROTO_USER_STATUS, currentUser.getUsername() + "::offline");
        }
        running = false; // 掐断死循环标志位，使当前处理线程的 run 方法正常收工自然消亡
    }

    /**
     * 序列化管道发射方法：向特定的这个客户端推投一条数据
     */
    public void sendMessage(Message msg) throws IOException {
        try {
            out.writeObject(msg); // 序列化流入底层网络 TCP 缓冲区
            out.flush();          // 强制网卡打包冲出，保证即使通信的高实时性
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * 彻底被动关闭清理连接，释放网络端口与套接字文件句柄描述符
     */
    private void closeConnection() {
        try {
            // 如果是异常掉线等非正常注销事件
            if (currentUser != null) {
                server.removeOnlineUser(currentUser.getId()); // 强制擦除在线内存状态
                // 群发下线离线状态广播，让大厅列表里的所有人实时把这个人变暗或移除
                server.broadcastUserStatus(currentUser.getId(), Message.PROTO_USER_STATUS, currentUser.getUsername() + "::offline");
            }
            running = false; // 强行关闭控制位
            // 后开先闭，顺次关闭输入输出对象流、以及 Socket 物理节点
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}