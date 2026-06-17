package model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Message implements Serializable {
    //统一消息通信协议与数据模型类
    // 确保序列化版本号一致，防止客户端和服务端因编译环境不同而导致反序列化失败（InvalidClassException）
    private static final long serialVersionUID = 1L;

    // ==================== 一、网络控制命令协议常量 (protocol) ====================
    // ---- 1. 用户认证模块（100~105） ----
    public static final int PROTO_LOGIN = 100;            // 客户端发起登录请求
    public static final int PROTO_LOGIN_SUCCESS = 101;    // 服务端响应：登录成功验证放行
    public static final int PROTO_LOGIN_FAIL = 102;       // 服务端响应：登录失败（拒绝指令）

    public static final int PROTO_REGISTER = 103;         // 客户端发起注册请求
    public static final int PROTO_REGISTER_SUCCESS = 104; // 服务端响应：注册成功
    public static final int PROTO_REGISTER_FAIL = 105;    // 服务端响应：注册失败（如账号判重）

    // ---- 2. 实时社交与检索模块（110~115） ----
    public static final int PROTO_CHAT = 200;             // 双人私密实时聊天消息
    public static final int PROTO_SEARCH_USER = 110;      // 关键词（用户名/昵称/城市）模糊搜索
    public static final int PROTO_ONLINE_USERS = 111;     // 索取当前在线人员名单
    public static final int PROTO_USER_LIST = 112;        // 服务端响应：返回用户数据流

    // ---- 3. 全局状态与会话维护模块 ----
    public static final int PROTO_UPDATE_PROFILE = 113;   // 更新个人详细档案
    public static final int PROTO_LOGOUT = 114;           // 客户端主动发起注销退出登录
    public static final int PROTO_USER_STATUS = 115;      // 全网广播：用户上下线状态变更通知

    public static final int PROTO_GET_PROFILE = 700;      // 调取指定用户的完整隐私相亲档案

    // ---- 4. 动态广场模块（900~931） ----
    public static final int PROTO_CREATE_POST = 900;      // 自由发布心情/恋爱动态
    public static final int PROTO_POST_LIST = 910;        // 向广场拉取朋友圈动态列表数据
    public static final int PROTO_LIKE_POST = 920;        // 触发点赞 / 取消点赞行为
    public static final int PROTO_COMMENT_POST = 930;     // 触发投递单条新评论
    public static final int PROTO_COMMENT_LIST = 931;     // 索取特定帖子的评论大名单

    // ---- 5. 高级条件筛选与数据持久化模块 ----
    public static final int PROTO_FILTER_USERS = 340;       // 高级组合维度（年龄、薪资、定居等）筛选检索
    public static final int PROTO_SAVE_FILE = 800;          // 本地数据序列化导出成功后的系统保存回执


    // ==================== 二、消息实体底层字段定义 ====================
    private int id;                 // 消息在数据库中的自增主键唯一标识 ID
    private int protocol;           // 核心：当前数据包的协议指令暗号（取值来自上方各 PROTO_ 常量）
    private int fromUserId;         // 发送者的用户 ID
    private int toUserId;           // 接收者的用户 ID（如果是发给服务器或朋友圈，通常置为 0）
    private String fromUsername;    // 发送者的账户名/昵称
    private String toUsername;      // 接收者的账户名/昵称
    private String content;         // 核心文本载体：聊天话语、或者是用自研 "::" 编解码拼接的复杂条件串


    public Message() {}
    public Message(int protocol, int fromUserId, int toUserId, String content) {
        this.protocol = protocol; this.fromUserId = fromUserId; this.toUserId = toUserId; this.content = content;
    }
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getProtocol() { return protocol; }

    public void setProtocol(int protocol) { this.protocol = protocol; }

    public int getFromUserId() { return fromUserId; }
    public void setFromUserId(int fromUserId) { this.fromUserId = fromUserId; }

    public int getToUserId() { return toUserId; }
    public void setToUserId(int toUserId) { this.toUserId = toUserId; }

    public String getFromUsername() { return fromUsername; }
    public void setFromUsername(String fromUsername) {this.fromUsername = fromUsername;}

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

}
