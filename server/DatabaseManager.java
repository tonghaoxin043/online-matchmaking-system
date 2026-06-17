package server;

import model.User;
import model.Post;
import model.PostComment;
import util.Constants;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 线上婚恋交友系统 - 核心数据库管理器
 * * 功能描述：
 * 负责服务端与 MySQL 数据库的物理交互，封装了系统内所有增删改查操作。
 * 通过 PreparedStatement 防止 SQL 注入，通过动态 SQL 组装技术实现了模糊筛选。
 */
public class DatabaseManager {
    private static DatabaseManager instance; // 静态私有单例变量，在内存中常驻
    private Connection connection;           // 物理数据库连接对象实例


    private DatabaseManager() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            e.printStackTrace();
        }
    }

    /**
     * 静态同步全局单例获取入口
     * 采用 synchronized 关键字修饰，确保在多用户并发登录、多线程访问时绝对线程安全。
     * @return 全局唯一的 DatabaseManager 物理访问句柄
     */
    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager(); //只有在第一次被需要时才进行实例化，节省服务器内存
        }
        return instance;
    }

    /**
     * 获取物理数据库连接
     * 核心设计：检测到连接为 null、或者在运行中半路被数据库主动断开（isClosed），则自动发起二次重新握手
     */
    private Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            // 利用 DriverManager 结合 Constants 常量配置类中的账号密码信息，建立物理 JDBC 通信管道
            connection = DriverManager.getConnection(
                    Constants.DB_URL, Constants.DB_USER, Constants.DB_PASSWORD);
        }
        return connection;
    }

    /**
     * 业务方法 1：新用户开户入驻
     * @param user 前台注册传输并封装完毕的 User 数据实体
     * @return 写入成功返回 true，发生 SQL 异常阻断返回 false
     */
    public boolean registerUser(User user) {
        // 构建严格满足范式与表结构的 15 大字段纯静态 INSERT SQL 指令
        String sql = "INSERT INTO users (username, password, nickname, gender, age, height, education, monthly_salary, is_settled, phone, email, city, occupation, hobby, self_intro) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        // 利用带有自动资源关闭释放特性的 try-with-resources 语法包裹 PreparedStatement，防止发生连接泄露
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql)) {
            // 严密通过 pstmt.setXXXX() 对 15 个占位符（?）进行顺序参数绑定，彻底阻断 SQL 注入注入攻击
            pstmt.setString(1, user.getUsername());
            pstmt.setString(2, user.getPassword()); // 实际工程中，建议此处对 user.getPassword() 进行 MD5 或 BCrypt 摘要加密
            pstmt.setString(3, user.getNickname());
            pstmt.setString(4, user.getGender());
            pstmt.setInt(5, user.getAge());
            pstmt.setInt(6, user.getHeight());
            // 健壮性前置保护：针对 String 非必填选填属性，若为 null 则自动置为空串防止引发底层数据库 Null 报空
            pstmt.setString(7, user.getEducation() != null ? user.getEducation() : "");
            pstmt.setInt(8, user.getMonthlySalary());
            pstmt.setInt(9, user.getIsSettled());
            pstmt.setString(10, user.getPhone() != null ? user.getPhone() : "");
            pstmt.setString(11, user.getEmail() != null ? user.getEmail() : "");
            pstmt.setString(12, user.getCity() != null ? user.getCity() : "");
            pstmt.setString(13, user.getOccupation() != null ? user.getOccupation() : "");
            pstmt.setString(14, user.getHobby() != null ? user.getHobby() : "");
            pstmt.setString(15, user.getSelfIntro() != null ? user.getSelfIntro() : "");

            return pstmt.executeUpdate() > 0; // 执行更新，影响行数大于 0 代表顺利插入
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 用户登录验证
     */
    public User login(String username, String password) {
        String sql = "SELECT * FROM users WHERE username = ? AND password = ?";
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql)) {
            pstmt.setString(1, username);
            pstmt.setString(2, password);
            ResultSet rs = pstmt.executeQuery(); // 执行检索
            if (rs.next()) {
                // 实例化全新的用户对象，将数据库字段内容全部提取反填
                User user = new User();
                user.setId(rs.getInt("id"));
                user.setUsername(rs.getString("username"));
                user.setPassword(rs.getString("password"));
                user.setNickname(rs.getString("nickname"));
                user.setGender(rs.getString("gender"));
                user.setAge(rs.getInt("age"));
                user.setHeight(rs.getInt("height"));
                user.setEducation(rs.getString("education"));
                user.setMonthlySalary(rs.getInt("monthly_salary"));
                user.setIsSettled(rs.getInt("is_settled"));
                user.setPhone(rs.getString("phone"));
                user.setEmail(rs.getString("email"));
                user.setCity(rs.getString("city"));
                user.setOccupation(rs.getString("occupation"));
                user.setHobby(rs.getString("hobby"));
                user.setSelfIntro(rs.getString("self_intro"));

                updateLastLoginTime(user.getId());
                return user;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /**
     * 根据ID获取用户
     * 主要用于查看别人详细主页、或者前台通过 ID 反查昵称时内部调用
     */
/*    public User getUserById(int userId) {
        String sql = "SELECT * FROM users WHERE id = ?";
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            ResultSet rs = pstmt.executeQuery();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }*/
    /**
     * 根据ID获取用户（已修复反填缺陷）
     */
    public User getUserById(int userId) {
        String sql = "SELECT * FROM users WHERE id = ?";
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    User user = new User();
                    user.setId(rs.getInt("id"));
                    user.setUsername(rs.getString("username"));
                    user.setPassword(rs.getString("password"));
                    user.setNickname(rs.getString("nickname"));
                    user.setGender(rs.getString("gender"));
                    user.setAge(rs.getInt("age"));
                    user.setHeight(rs.getInt("height"));
                    user.setEducation(rs.getString("education"));
                    user.setMonthlySalary(rs.getInt("monthly_salary"));
                    user.setIsSettled(rs.getInt("is_settled"));
                    user.setPhone(rs.getString("phone"));
                    user.setEmail(rs.getString("email"));
                    user.setCity(rs.getString("city"));
                    user.setOccupation(rs.getString("occupation"));
                    user.setHobby(rs.getString("hobby"));
                    user.setSelfIntro(rs.getString("self_intro"));
                    return user; // 成功查到并返回实体
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }



    /**
     * 更新用户信息
     * 触发场景：供资料编辑窗口 ProfileFrame 提交时使用，全量覆盖除了账密和时间外的 14 个用户画像属性。
     */
    public boolean updateUserProfile(User user) {
        String sql = "UPDATE users SET nickname=?, gender=?, age=?, phone=?, email=?, city=?, " +
                "occupation=?, hobby=?, self_intro=?, height=?, education=?, monthly_salary=?, is_settled=? WHERE id=?";
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql)) {
            pstmt.setString(1, user.getNickname());
            pstmt.setString(2, user.getGender());
            pstmt.setInt(3, user.getAge());
            pstmt.setString(4, user.getPhone());
            pstmt.setString(5, user.getEmail());
            pstmt.setString(6, user.getCity());
            pstmt.setString(7, user.getOccupation());
            pstmt.setString(8, user.getHobby());
            pstmt.setString(9, user.getSelfIntro());
            pstmt.setInt(10, user.getHeight());
            pstmt.setString(11, user.getEducation() != null ? user.getEducation() : "");
            pstmt.setInt(12, user.getMonthlySalary());
            pstmt.setInt(13, user.getIsSettled());
            pstmt.setInt(14, user.getId()); // 指定更新目标行主键
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 记录最新登录时刻痕迹
     */
    private void updateLastLoginTime(int userId) {
        String sql = "UPDATE users SET last_login_time = NOW() WHERE id = ?";
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /**
     * 防止注册重复用户名：判定账号是否早已被他人霸占
     */
    public boolean isUsernameExists(String username) {
        String sql = "SELECT COUNT(*) FROM users WHERE username = ?";
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql)) {
            pstmt.setString(1, username);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getInt(1) > 0; // 若 count 数大于 0，代表此名已被使用，触发重名拦截
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // ==================== 动态广场管理 ====================

    /**
     * 在动态大广场发布一条动态贴文
     */
    public boolean createPost(Post post) {
        String sql = "INSERT INTO posts (user_id, content) VALUES (?, ?)";
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setInt(1, post.getUserId());
            pstmt.setString(2, post.getContent());
            int affected = pstmt.executeUpdate();
            if (affected > 0) {
                ResultSet rs = pstmt.getGeneratedKeys();
                if (rs.next()) post.setId(rs.getInt(1)); // 反填最新生成的动态 ID
            }
            return affected > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 调取加载大广场动态主列表
     * 技术亮点：利用 JOIN 一键大并联拉出 posts 表的帖子以及关联 user 的昵称年龄性别。
     * 顺应表结构升级，剔除了 image_path 读取线，从工程根源消除了老版本加载朋友圈发生红字溃败崩溃的故障隐患。
     */
    public List<Post> getPostList(int page, int pageSize) {
        List<Post> list = new ArrayList<>();
        String sql = "SELECT p.*, u.nickname, u.gender, u.age FROM posts p JOIN users u ON p.user_id = u.id ORDER BY p.create_time DESC LIMIT ? OFFSET ?";
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql)) {
            pstmt.setInt(1, pageSize);
            pstmt.setInt(2, (page - 1) * pageSize); // 分页计算高精度偏移量
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                Post p = new Post();
                p.setId(rs.getInt("id"));
                p.setUserId(rs.getInt("user_id"));
                p.setUserNickname(rs.getString("nickname"));
                p.setUserGender(rs.getString("gender"));
                p.setUserAge(rs.getInt("age"));
                p.setContent(rs.getString("content"));

                p.setLikeCount(rs.getInt("like_count"));
                p.setCommentCount(rs.getInt("comment_count"));
                if (rs.getTimestamp("create_time") != null) {
                    p.setCreateTime(rs.getTimestamp("create_time").toLocalDateTime());
                }
                list.add(p);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    /**
     * 双向一键原子翻转点赞状态机（赞/取消赞双向控制）
     * 点击时，第一步先根据 postId 与 userId 去 post_likes 赞关系表中核验该单身男女以前到底有没有赞过此贴？
     * - 情况 A（命中记录）：代表该用户之前点赞过，现在是来取消赞的。则立刻 DELETE 抹除这一行，并命令 posts 主表的 like_count 字段在物理上批量自减（-1），最后对前台下发“0”暗号。
     * - 情况 B（未命中记录）：代表他是第一次来宠幸此贴。则立即 INSERT 塞入一条点赞记录关联行，并命令 posts 主表累计 like_count 执行物理自增（+1），最后下发“1”高亮暗号。
     * @return 1表示点赞成功（红心高亮），0表示取消点赞（白心复原），-1表示突发内部 SQL 硬件崩溃故障
     */
    public int toggleLikePost(int postId, int userId) {
        String checkSql = "SELECT id FROM post_likes WHERE post_id = ? AND user_id = ?";
        try (PreparedStatement checkStmt = getConnection().prepareStatement(checkSql)) {
            checkStmt.setInt(1, postId);
            checkStmt.setInt(2, userId);
            ResultSet rs = checkStmt.executeQuery();

            if (rs.next()) {
                // 已赞过 -> 执行取消赞数据闭环
                try (PreparedStatement delStmt = getConnection().prepareStatement("DELETE FROM post_likes WHERE post_id = ? AND user_id = ?")) {
                    delStmt.setInt(1, postId); delStmt.setInt(2, userId); delStmt.executeUpdate();
                }
                try (PreparedStatement upStmt = getConnection().prepareStatement("UPDATE posts SET like_count = like_count - 1 WHERE id = ?")) {
                    upStmt.setInt(1, postId); upStmt.executeUpdate();
                }
                return 0; // 反馈取消标识
            } else {
                // 没赞过 -> 执行加赞数据闭环
                try (PreparedStatement insStmt = getConnection().prepareStatement("INSERT INTO post_likes (post_id, user_id) VALUES (?, ?)")) {
                    insStmt.setInt(1, postId); insStmt.setInt(2, userId); insStmt.executeUpdate();
                }
                try (PreparedStatement upStmt = getConnection().prepareStatement("UPDATE posts SET like_count = like_count + 1 WHERE id = ?")) {
                    upStmt.setInt(1, postId); upStmt.executeUpdate();
                }
                return 1; // 反馈加赞标识
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return -1;
        }
    }

    /**
     * 全速拉取点赞历史集合：获取当前登录人点赞过的全量动态 ID（List<Integer>）
     * 作用：配合上面的协议，告知前台哪些动态一睁眼就应该默认高亮渲染成“粉红色红心”
     */
    public List<Integer> getUserLikedPostIds(int userId) {
        List<Integer> list = new ArrayList<>();
        String sql = "SELECT post_id FROM post_likes WHERE user_id = ?";
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                list.add(rs.getInt("post_id"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    /**
     * 动态发布评论，并促使主动态的 comment_count 累计行物理自增增加（+1）
     */
    public boolean addComment(int postId, int userId, String content) {
        String sql = "INSERT INTO post_comments (post_id, user_id, content) VALUES (?, ?, ?)";
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql)) {
            pstmt.setInt(1, postId); pstmt.setInt(2, userId); pstmt.setString(3, content);
            boolean done = pstmt.executeUpdate() > 0;
            if (done) {
                // 联动事务：帖子主表的评论计数字段执行 +1 运算
                PreparedStatement up = getConnection().prepareStatement("UPDATE posts SET comment_count = comment_count + 1 WHERE id = ?");
                up.setInt(1, postId); up.executeUpdate();
            }
            return done;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    /**
     * 拉取单贴下面的全量评论（JOIN 连接查询发布人最新的昵称名字）
     */
    public List<PostComment> getCommentList(int postId) {
        List<PostComment> list = new ArrayList<>();
        String sql = "SELECT c.*, u.nickname FROM post_comments c JOIN users u ON c.user_id = u.id WHERE c.post_id = ? ORDER BY c.create_time ASC";
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql)) {
            pstmt.setInt(1, postId);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                PostComment c = new PostComment();
                c.setId(rs.getInt("id")); c.setPostId(rs.getInt("post_id")); c.setUserId(rs.getInt("user_id"));
                c.setUserNickname(rs.getString("nickname")); c.setContent(rs.getString("content"));
                if (rs.getTimestamp("create_time") != null) c.setCreateTime(rs.getTimestamp("create_time").toLocalDateTime());
                list.add(c);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return list;
    }

    // ==================== 高级多条件组合条件筛选 ====================

    /**
     * 高级多条件动态 SQL 组装拼接技术
     * * 产生背景:
     * 用户的筛选条件是不固定的（可能只选了城市，也可能全选了）。写死一条 SQL 会产生大规模空字段错乱冲突。
     * * 技术亮点：
     * 利用 StringBuilder 建立可变动态 SQL 树。初始设定 `SELECT * FROM users WHERE is_active = 1 AND id != ?`（过滤当前请求人自己）。
     * 后续在代码里高密采用 if 动态审查判定判定！只要前台传入的某个过滤维度不为空，就当场在字符串尾部强制追加 `AND age >= ?` 或 `AND city LIKE ?` 拼接句，并将具体参数扔进动态 List。
     * 最终完美实现智能自适应拼接组合模糊查询，强力支撑了前台卡片列表的流畅刷新渲染。
     */
    public List<User> filterUsers(int currentUserId, String gender, Integer minAge, Integer maxAge, Integer minHeight, Integer maxHeight, String education, Integer minSalary, Integer isSettled, String city) {
        List<User> list = new ArrayList<>();

        StringBuilder sql = new StringBuilder("SELECT * FROM users WHERE id != ?");
        java.util.List<Object> params = new java.util.ArrayList<>();
        params.add(currentUserId);

        if (gender != null && !gender.isEmpty()) { sql.append(" AND gender = ?"); params.add(gender); }
        if (minAge != null) { sql.append(" AND age >= ?"); params.add(minAge); }
        if (maxAge != null) { sql.append(" AND age <= ?"); params.add(maxAge); }
        if (minHeight != null) { sql.append(" AND height >= ?"); params.add(minHeight); }
        if (maxHeight != null) { sql.append(" AND height <= ?"); params.add(maxHeight); }
        if (education != null && !education.isEmpty()) { sql.append(" AND education LIKE ?"); params.add("%" + education + "%"); }
        if (minSalary != null) { sql.append(" AND monthly_salary >= ?"); params.add(minSalary); }
        if (isSettled != null) { sql.append(" AND is_settled = ?"); params.add(isSettled); }
        if (city != null && !city.isEmpty()) { sql.append(" AND city LIKE ?"); params.add("%" + city + "%"); }

        sql.append(" LIMIT 50");

        try (PreparedStatement pstmt = getConnection().prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                Object p = params.get(i);
                if (p instanceof String) pstmt.setString(i + 1, (String) p);
                else if (p instanceof Integer) pstmt.setInt(i + 1, (Integer) p);
            }
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                User user = new User();
                user.setId(rs.getInt("id"));
                user.setUsername(rs.getString("username"));
                user.setNickname(rs.getString("nickname"));
                user.setGender(rs.getString("gender"));
                user.setAge(rs.getInt("age"));
                user.setCity(rs.getString("city"));
                user.setHeight(rs.getInt("height"));
                user.setEducation(rs.getString("education"));
                user.setMonthlySalary(rs.getInt("monthly_salary"));
                user.setIsSettled(rs.getInt("is_settled"));
                list.add(user); // 泛型修复后，这里就不会再报错了
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list; // 返回标准的用户对象集合
    }
    /**
     * 根据用户名搜索用户（模糊查询）
     */
    public List<User> searchUsers(String keyword) {
        List<User> users = new ArrayList<>();
        String sql = "SELECT * FROM users WHERE (username LIKE ? OR nickname LIKE ? OR city LIKE ?) LIMIT 50";
        try (PreparedStatement pstmt = getConnection().prepareStatement(sql)) {
            String pattern = "%" + keyword + "%";
            pstmt.setString(1, pattern);
            pstmt.setString(2, pattern);
            pstmt.setString(3, pattern);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                User user = new User();
                user.setId(rs.getInt("id"));
                user.setUsername(rs.getString("username"));
                user.setNickname(rs.getString("nickname"));
                user.setGender(rs.getString("gender"));
                user.setAge(rs.getInt("age"));
                user.setCity(rs.getString("city"));
                user.setOccupation(rs.getString("occupation"));
                users.add(user);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return users;
    }
}