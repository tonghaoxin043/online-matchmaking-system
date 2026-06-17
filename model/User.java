package model;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 线上婚恋交友系统 - 核心用户实体类
 * * 功能描述：
 * 作为整个交友系统最重要的信息载体，映射数据库中的用户表（`users`）。
 * 完整内聚了用户的身份鉴权资产（账密）、深度红娘核心画像（身高、薪资、是否定居等）、
 * 基本联系方式，以及服务端的生命周期和在线状态管控状态。
 */
public class User implements Serializable {
    // 确保序列化版本号一致，保证客户端与服务端反序列化时的底层兼容性与安全性
    private static final long serialVersionUID = 1L;

    // ==================== 一、核心用户特征属性字段定义 ====================
    private int id;                  // 账号唯一主键标识 ID（自增）
    private String username;         // 登录系统的唯一账号（用户名）
    private String password;         // 登录安全密码（建议入库前进行 MD5/BCrypt 加密）
    private String nickname;         // 在交友大厅公开展示的个人昵称
    private String gender;           // 性别标志位：'M' 代表男（Male），'F' 代表女（Female）
    private int age;                 // 年龄
    private int height;              // 身高（计量单位：cm）
    private String education;        // 最高学历（如：大专、本科、硕士、博士）
    private int monthlySalary;       // 个人月收入 / 月薪（计量单位：元）
    private int isSettled;           // 常驻城市定居状况：0 代表未定居，1 代表已购房/已定居
    private String phone;            // 私密联系电话（手机号）
    private String email;            // 电子邮箱
    private String city;             // 寻缘常驻城市（如：郑州、洛阳）
    private String occupation;       // 个人从事的具体职业
    private String hobby;            // 兴趣爱好特征标签（用于模糊匹配推荐）
    private String selfIntro;        // 沉浸式自我介绍 / 恋爱宣言（大文本域）

    // ==================== 二、服务端生命周期与控制状态字段 ====================
    /**
     * 无参默认构造函数
     * 核心作用：提供给反射机制、ORM 框架、或基于 ObjectInputStream
     * 从网络字节流中反序列化创建对象实体时隐式调用。
     */
    public User() {
    }

    /**
     * 紧凑型的快速注册专用重载构造函数
     *
     * @param username 新注册的登录账号
     * @param password 新注册的密码
     * @param nickname 用户初始昵称
     */
    public User(String username, String password, String nickname) {
        this.username = username;
        this.password = password;
        this.nickname = nickname;

        // 前端体验友好防御补丁：
        // 赋予安全合规的初始化默认参数，防止某些非空业务线或者组件引发 NullPointerException 异常。
        this.gender = "M";  // 注册默认初始化性别设为：男
        this.age = 18;       // 注册默认初始化年龄设为：18岁
    }

    // ==================== 三、标准 POJO 属性封装的 Getters & Setters ====================

    public int getId() {
        return id;
    }
    public void setId(int id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }
    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }
    public void setPassword(String password) {
        this.password = password;
    }

    public String getNickname() {
        return nickname;
    }
    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getGender() {
        return gender;
    }
    public void setGender(String gender) {
        this.gender = gender;
    }

    public int getAge() {
        return age;
    }
    public void setAge(int age) {
        this.age = age;
    }

    public int getHeight() {
        return height;
    }
    public void setHeight(int height) {
        this.height = height;
    }

    public String getEducation() {
        return education;
    }
    public void setEducation(String education) {
        this.education = education;
    }

    public int getMonthlySalary() {
        return monthlySalary;
    }
    public void setMonthlySalary(int monthlySalary) {
        this.monthlySalary = monthlySalary;
    }

    public int getIsSettled() {
        return isSettled;
    }
    public void setIsSettled(int isSettled) {
        this.isSettled = isSettled;
    }

    public String getPhone() {
        return phone;
    }
    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }
    public void setEmail(String email) {
        this.email = email;
    }

    public String getCity() {
        return city;
    }
    public void setCity(String city) {
        this.city = city;
    }

    public String getOccupation() {
        return occupation;
    }
    public void setOccupation(String occupation) {
        this.occupation = occupation;
    }

    public String getHobby() {
        return hobby;
    }
    public void setHobby(String hobby) {
        this.hobby = hobby;
    }

    public String getSelfIntro() {
        return selfIntro;
    }
    public void setSelfIntro(String selfIntro) {
        this.selfIntro = selfIntro;
    }

}
