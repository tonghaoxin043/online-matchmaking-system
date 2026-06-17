
package client;

import model.Message;
import java.io.*;
import java.net.Socket;

public class ClientSocket {
    // ---- 核心网络属性 ----
    private Socket socket;            // 底层原生 TCP 套接字对象
    private ObjectOutputStream out;   // 对象输出流：用于将 Java 对象（Message）序列化为字节流并发送出去
    private ObjectInputStream in;     // 对象输入流：用于将收到的网络字节流反序列化回 Java 对象（Message）
    private boolean connected = false; // 全局连接状态标志位：true 代表连接正常，false 代表未连接或断开

    private MessageListener listener;

    /**
     * 消息监听与状态回调接口（观察者模式）
     * 允许 UI 界面层订阅网络状态变化和新消息事件，实现网络层与 UI 层的解耦
     */
    public interface MessageListener {
        //当接收到服务器转发或推送过来的任意业务消息（如：聊天内容、匹配结果、系统通知）时触发
        void onMessageReceived(Message msg);

        //当网络连接状态发生改变（成功、断开、失败）时触发，用于 UI 界面弹出提示
        //connected 当前最新网络状态，message 对应的文字提示信息
        void onConnectionStatus(boolean connected, String message);
    }

    //提供给外部（如登录窗体或主窗体）注册监听器的方法
    public void setMessageListener(MessageListener l) {
        this.listener = l;
    }

    //获取当前正在生效的消息监听器
    public MessageListener getMessageListener() {
        return listener;
    }

    public boolean connect(String host, int port) {
        try {
            // 1. 实例化 Socket，向指定的 IP 和端口发起 TCP 三次握手连接（此操作会阻塞直至成功或超时）
            socket = new Socket(host, port);
            // 2. 初始化网络输出流（ObjectOutputStream）
            //  关键技术点：在 Socket 编程中，必须先创建输出流并调用 flush()，然后再创建输入流！
            // 因为 ObjectInputStream 的构造方法在读取对端输出流的 Header 之前会一直保持阻塞。
            // 如果两端都先创建输入流，就会陷入互相等待的死锁状态。
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            // 3. 初始化网络输入流，准备接收来自服务器的数据
            in = new ObjectInputStream(socket.getInputStream());
            // 4. 修改状态标志：网络链路已通
            connected = true;
            // 5. 组装后台消息接收线程（使用 Lambda 表达式简化 Runnable 编写）
            // 原因：in.readObject() 是一个完全阻塞的方法，必须放在独立子线程中运行，否则会导致 Swing UI 界面彻底卡死
            Thread t = new Thread(() -> {
                try {
                    // 只要当前网络保持连接状态，就持续进行死循环监听
                    while (connected) {
                        // 阻塞式读取：程序会停在这一行，直到网络上有数据包到达或连接断开
                        Object obj = in.readObject();
                        if (obj instanceof Message && listener != null) {
                            listener.onMessageReceived((Message) obj);
                        }
                    }
                } catch (Exception e) {
                    if (connected) e.printStackTrace();
                } finally {
                    disconnect();
                }
            });
            t.setDaemon(true);
            t.start();
            if (listener != null) listener.onConnectionStatus(true, "连接成功");
            return true;
        } catch (IOException e) {
            if (listener != null) listener.onConnectionStatus(false, "连接失败: " + e.getMessage());
            return false;
        }
    }

    /**
     * 向服务器发送消息数据包（供各个功能界面，如聊天发送按钮、匹配按钮等跨线程调用）
     *
     * @param msg 需要发送出去的 Message 对象
     */
    public void sendMessage(Message msg) {
        try {
            // 确保输出流已被正确初始化
            if (out != null) {
                out.writeObject(msg);// 将 Message 对象转换为字节流写入网络缓冲区
                out.flush();// 强制将缓冲区内的数据打包通过网卡发送，确保消息的实时性
            }
        } catch (IOException e) {
            if (listener != null) {
                listener.onConnectionStatus(false, "发送消息失败");
            }
        }
    }

    /**
     * 主动断开与服务器的连接，释放所有被占用的系统资源
     */
    public void disconnect() {
/*        if (!connected) return;
        connected = false;*/
        connected = false; // 首先将标志位置为 false，这将使后台监听线程的 while 循环自然安全地终止
        try {
            // 按照“后开先闭”的原则，逐个对网络流和套接字进行关闭
            if (out != null) out.close(); // 关闭输出流
            if (in != null) in.close();// 关闭输入流
            // 如果底层套接字存在且未被关闭，则执行关闭操作
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        if (listener != null) {
            listener.onConnectionStatus(false, "与服务器连接断开");
        }
    }
}
