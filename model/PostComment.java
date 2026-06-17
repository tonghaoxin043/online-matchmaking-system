package model;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 线上婚恋交友系统 - 动态评论实体类
 * * 功能描述：
 * 该类作为整个系统朋友圈互动线中“用户评论”的数据实体。
 * 当有用户在动态广场（PostFeedPanel）给某个小哥哥/小姐姐的动态敲下评论、
 * 或者点击“查看评论”从服务器调取历史评论流平铺展示时，系统在内存和网络中维护的都是该类的对象实例。
 */
public class PostComment implements Serializable {
    // 确保序列化版本号一致，保证客户端与服务端反序列化时的底层兼容性与安全性
    private static final long serialVersionUID = 1L;

    // ==================== 评论实体底层属性字段 ====================
    private int id;                  // 评论在数据库表中的自增主键唯一标识 ID
    private int postId;              // 该评论所属的【目标帖子 ID】
    private int userId;              // 发表当前评论的【用户 ID】

    /*
     * 核心设计精髓：高并发查询性能优化（字段冗余设计）
     * * 作用描述：
     * 这里直接在评论实体内冗余了发表评论人的个人昵称（userNickname）。
     * 当用户在广场点击“查看评论”时，服务端只需要一行极简的 SQL 语句去查询评论表（Where post_id = xxx），
     * 就能当场连带出所有评论人的昵称并完成展示。
     * 这彻底避免了高并发下再去跟 user 表进行昂贵的多表联合（JOIN）查询，大大降低了数据库 CPU 的计算负载，提高了响应速度。
     */
    private String userNickname;     // 冗余字段：发表这则评论的用户的个人昵称

    private String content;          // 评论的纯文本正文内容（如“这个小哥哥太帅了！”、“支持一下！”）
    private LocalDateTime createTime; // 这则评论诞生/入库时的精确系统时钟时间戳

    /**
     * 无参默认构造函数
     */
    public PostComment() {}

    // ==================== 标准 POJO 属性封装的 Getters & Setters ====================

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    /**
     * 获取当前评论所依附的帖子 ID
     */
    public int getPostId() { return postId; }
    public void setPostId(int postId) { this.postId = postId; }

    /**
     * 获取发表当前评论的用户 ID
     */
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getUserNickname() { return userNickname; }
    public void setUserNickname(String userNickname) { this.userNickname = userNickname; }

    /**
     * 提取评论的纯文本正文内容
     */
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}