package model;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 线上婚恋交友系统 - 朋友圈动态实体类
 * * 功能描述：
 * 该类作为整个系统的朋友圈动态数据载体。
 * 当用户在广场发布告白、生活动态，或者系统需要从数据库捞取动态列表平铺展示时，
 * 都是在内存中维护、在网络中传输这个 Post 对象实体。
 */
public class Post implements Serializable {
    // 确保序列化版本号一致，保证客户端与服务端之间对象序列化与反序列化的兼容性
    private static final long serialVersionUID = 1L;

    // ==================== 动态实体底层属性字段 ====================
    private int id;                  // 动态在数据库表中的自增主键唯一标识 ID（帖子ID）
    private int userId;              // 发帖人的用户 ID

    /*
     * 核心设计亮点：冗余字段设计（昵称、性别、年龄）
     * * 作用描述：
     * 为了让动态的加载速度达到极致，这里在帖子实体内直接冗余了发布人的昵称、性别和年龄。
     * 这样客户端在渲染朋友圈卡片流时，只需要一条 SQL 语句查询 posts 表就能拿到名片头部所需的一切基础特征，
     * 彻底避免了高并发下再去频繁做 user 表的多表 Join 关联查询，极大地减轻了数据库的并发读取压力。
     */
    private String userNickname;     // 冗余字段：发帖人的个人昵称
    private String userGender;       // 冗余字段：发帖人的性别（M/F）
    private int userAge;             // 冗余字段：发帖人的年龄

    private String content;          // 动态的文字正文内容（如脱单宣言、心情、表白话语）
    private String imagePath;        // 动态附带图片的物理/服务器存储路径（预留拓展）
    private int likeCount;           // 该条动态累计斩获的点赞总数
    private int commentCount;        // 该条动态累计收到的评论总数
    private LocalDateTime createTime; // 这条动态诞生/发布时的精确系统时钟时间戳


    // ==================== 标准 POJO 属性封装的 Getters & Setters ====================

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getUserNickname() { return userNickname; }
    public void setUserNickname(String userNickname) { this.userNickname = userNickname; }

    public String getUserGender() { return userGender; }
    public void setUserGender(String userGender) { this.userGender = userGender; }

    public int getUserAge() { return userAge; }
    public void setUserAge(int userAge) { this.userAge = userAge; }

    /**
     * 提取这条朋友圈的文字正文
     */
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public int getLikeCount() { return likeCount; }
    public void setLikeCount(int likeCount) { this.likeCount = likeCount; }

    public int getCommentCount() { return commentCount; }
    public void setCommentCount(int commentCount) { this.commentCount = commentCount; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}