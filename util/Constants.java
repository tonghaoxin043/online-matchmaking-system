package util;

/**
 * 线上婚恋交友系统 - 全局系统常量配置类
 * * 功能描述：
 * 该类集中管理整个 C/S 框架所需的静态控制常量。
 * 包含：服务端物理监听端口、JDBC 数据库驱动连接凭证、本地文件持久化 I/O 目录树、以及在线状态属性标志。
 */
public class Constants {
    // 服务端 ServerSocket 物理常驻监听的 TCP 端口号
    public static final int SERVER_PORT = 8888;
    public static final String DB_URL = "jdbc:mysql://localhost:3306/matchmaking_db?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf8&allowPublicKeyRetrieval=true";
    public static final String DB_USER = "root";       // 数据管理员登录账户名
    public static final String DB_PASSWORD = "123456"; // 数据库登录密码

    // 数据备份的物理磁盘根目录名称（项目下线的备份数据、日志都将常驻此文件夹）
    public static final String DATA_DIR = "matchmaking_data";
    // 细分导出目录：一键数据备份时，生成的 .txt 文本报告将自动流化写入该 exports 路径下
    public static final String EXPORT_DIR = DATA_DIR + "/exports";

    public static final int USER_OFFLINE = 0, USER_ONLINE = 1;

}