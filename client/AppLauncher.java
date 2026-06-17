package client;

import javax.swing.*;

/**
 * 线上婚恋交友系统 - 应用程序主入口
 * * 功能描述：
 * 该类包含了整个客户端的 main 方法，是程序运行的起点。
 * 主要负责初始化系统全局的 UI 样式（Look and Feel），并以线程安全的方式启动第一个窗口（登录界面）。
 */
public class AppLauncher {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            // 实例化登录窗体对象（LoginFrame）
            // 并调用 setVisible(true) 方法将其显示在屏幕上
            new LoginFrame().setVisible(true);
        });
    }
}