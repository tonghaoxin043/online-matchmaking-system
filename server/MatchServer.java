package server;

import model.Message;
import util.Constants;
import java.io.IOException;
import java.net.*;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class MatchServer {

/**
 * 线上婚恋交友系统 - 后端主网络服务器入口 (MatchServer)
 * * 功能描述：
 * 采用经典的 C/S（Client/Server）架构，基于原生的 Java Socket 编程实现。
 * 通过常驻后台死循环监听，为每一个连入的客户端动态切分出独立的专属子线程（ClientHandler）实现多并发处理。
 * 内部内聚了 ConcurrentHashMap 作为内存级的高并发状态机，统筹调度全网异性有缘人的上下线状态、私聊转发与群发广播。
 */

    private ServerSocket serverSocket; // 服务端主监听套接字句柄
    private boolean running = true;    // 全局运行控制标志位：控制服务器的主循环生命周期

    private final Map<Integer, ClientHandler> onlineClients = new ConcurrentHashMap<>();

/**
 * 服务器构造函数
 * 主要职责：初始化端口监听、重置数据历史状态锁、打出启动日志屏
 */
    public MatchServer() {
        try {
            //开辟物理 ServerSocket 通信端口，开始劫持网卡上的交友流量请求
            serverSocket = new ServerSocket(Constants.SERVER_PORT);
            serverSocket.setSoTimeout(1000);
            //打印控制台启动面板
            System.out.println("====== 婚恋交友服务端启动成功，监听端口: " + Constants.SERVER_PORT + " ======");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void start() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                new ClientHandler(socket, this).start();
            } catch (SocketTimeoutException ignored) {
            } catch (IOException e) {
                if (running) {
                    e.printStackTrace();
                }
            }
        }
    }



    //业务会话同步 1：将成功通过账密核验的用户，其 ID 及其线程句柄锚点，压入高并发内存字典中维护
    public void addOnlineUser(int id, ClientHandler h) {
        onlineClients.put(id, h);
    }

     //业务会话同步 2：移除在线用户会话
     //触发场景：用户点击退出登录、或者突发电脑关机、断网掉线时内部清理调用
    public void removeOnlineUser(int id) {
        onlineClients.remove(id);
    }

    //双人私聊网络路由追踪中枢：依据一个特定好友的目标 ID，反向从 ConcurrentHashMap 中精准拔出其对应的物理管道线程
    public ClientHandler getOnlineClient(int id) {
        return onlineClients.get(id);
    }


     //触发场景：当某用户刚刚成功上线、或者注销下线时，服务器需要让全网所有其他单身异性的在线列表刷新，变亮或移除该名片。
/*    public void broadcastUserStatus(int userId, int protocol, String content) {
        // 1. 实例化一封官方格式的系统公共系统通知消息包
        Message statusMsg = new Message(protocol, userId, 0, content);
        // 2. 利用增强型 for 循环，瞬间对当前 ConcurrentHashMap 物理内存在线的所有线程管道 values() 进行大并联遍历
        for (ClientHandler handler : onlineClients.values()) {
            if (handler.getCurrentUser() != null && handler.getCurrentUser().getId() != userId) {
                try {
                    // 3. 动态跨线程借道：调用各个异性好友线程各自独立的 sendMessage 网络输出流，
                    // 瞬间将状态变更指令像水波纹一样成排、多路异步群发扩散到全网所有人的客户端屏幕上！
                    handler.sendMessage(statusMsg);
                } catch (IOException e) {
                    e.printStackTrace(); // 遭遇某好友突然网络延迟或瞬断，捕获并强力继续往下遍历，绝不阻断其他人的广播
                }
            }
        }
    }*/

    public Map<Integer, ClientHandler> getOnlineClients() { return onlineClients; }
    public void broadcastUserStatus(int srcId, int protocol, String content) {
        Message msg = new Message(protocol, srcId, 0, content);
        onlineClients.forEach((id, handler) -> {
            if (id != srcId && handler.getCurrentUser() != null) {
                try { handler.sendMessage(msg); } catch (IOException ignored) {}
            }
        });
    }

    public void stop() {
        running = false;
        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        // 1. 初始化启动当前婚恋主服务器对象
        MatchServer server = new MatchServer();
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        // 2. 激发主循环，开始常驻后台守卫监听，大舞台开幕
        server.start();
    }
}
