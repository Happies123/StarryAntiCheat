package dev.starry.ac.checks.api;

public enum Check {

    SpeedA(Kind.MOVE, "按步速、药水和跳跃修正的单步水平速度"),
    SpeedB(Kind.MOVE, "20 个移动样本的累计路程"),
    SpeedC(Kind.MOVE, "按上一帧摩擦力和加速度预测水平位移"),
    StrafeA(Kind.MOVE, "空中二维水平速度矢量异常转向（AirStrafe / TargetStrafe）"),
    FlyA(Kind.MOVE, "连续空中位移与重力模型的偏差"),
    FlyB(Kind.MOVE, "无支撑悬停或极慢升降"),
    FlyC(Kind.MOVE, "单次腾空超过可达高度"),
    StepA(Kind.MOVE, "异常单步上台阶高度"),
    NoFallA(Kind.MOVE, "GroundSpoof 无支撑伪造着地、悬空包与 NoGround 检测"),
    NoSlowA(Kind.MOVE, "使用物品 0.2f 减速预测与双帧确认（覆盖平地与跳吃）"),
    NoSlowB(Kind.MOVE, "持续使用物品期间保持疾跑状态"),
    JesusA(Kind.MOVE, "长时间沿液体表面水平移动"),
    JesusB(Kind.MOVE, "水中二维物理模拟与液体移动/转向预测检测"),
    FastClimbA(Kind.MOVE, "在梯子或藤蔓上异常高速上升"),
    PhaseA(Kind.MOVE, "身体中心连续进入完整实心方块"),
    VelocityA(Kind.MOVE, "水平击退检测（含 99% 精确 WASD 物理模拟与多击累计比例）"),
    VelocityB(Kind.MOVE, "垂直击退检测（支持 99% 垂直减击退精确校验）"),

    ReachA(Kind.ACTION, "攻击包眼位到目标实体（含玩家与生物）客户端碰撞箱的射线距离"),
    HitBoxA(Kind.ACTION, "当前与上一视线均未命中目标历史碰撞箱"),
    BacktrackA(Kind.ACTION, "基于非战斗基线 RTT 对照的战斗下行延迟操纵与双通道分离检测"),
    FakeLagA(Kind.ACTION, "基于战斗期上行移动包方波脉冲与攻击同步度的延迟发包检测"),
    KillAuraB(Kind.ACTION, "对隔着完整实心墙的目标造成伤害"),
    KillAuraC(Kind.ACTION, "全版本隐身环绕假人检测（KillAura Bot）"),
    AimA(Kind.PACKET, "攻击时大幅转向又快速回正"),
    AimB(Kind.PACKET, "战斗旋转违背鼠标灵敏度 GCD 量化步进（非量化平滑自瞄）"),
    AimC(Kind.PACKET, "中小角度 Silent KillAura 甩头回正与纯水平 Ghost AimAssist 磁吸"),
    AimD(Kind.PACKET, "战斗大幅水平转向时俯仰角完全锁死或存在低于灵敏度下限的微调漂移"),
    AimE(Kind.PACKET, "面对移动目标时视线中心误差与方差持续过低（隐蔽锁头/黏着瞄准）"),
    AimF(Kind.PACKET, "0% 灵敏度绝对角量化指纹（0.0096f 模锁）与水平死区锁死"),
    AimG(Kind.PACKET, "同帧双转头攻击夹击或脱战单帧静默回正（Silent Rotation）"),
    AimH(Kind.PACKET, "双轴直线耦合、无过冲比例衰减与插值断层"),
    AimI(Kind.PACKET, "二阶角加速度盒状硬限幅与步长上限饱和"),
    AimJ(Kind.PACKET, "移动目标高精度双点锁头、三维跟瞄与零延迟变向追踪"),
    AimK(Kind.PACKET, "灵敏度覆写、10°插值阶跃、启发式双极抖动与锁停回正"),
    AimL(Kind.PACKET, "转头二维共线、ShortStop 速度缺口与 Bezier/Sigmoid 定比衰减"),
    AimM(Kind.PACKET, "原始偏航角 720° 阶跃注入、绝对角 GCD 模锁与非标灵敏度覆写检测"),
    AimN(Kind.PACKET, "目标变向零延迟响应与回归平滑零过冲锁跟检测"),

    KillAuraA(Kind.PACKET, "短时间内攻击多个不同实体"),
    AutoClickerA(Kind.PACKET, "战斗中每秒挥手次数过高"),
    AutoClickerB(Kind.PACKET, "成组的挥手间隔过于均匀"),
    NoSwingA(Kind.PACKET, "攻击前后均未挥手"),

    TimerA(Kind.PACKET, "移动包累计时间超前"),
    TimerB(Kind.PACKET, "持续超出每秒移动包预算"),
    BadPacketsA(Kind.PACKET, "移动坐标非有限或越界"),
    BadPacketsB(Kind.PACKET, "俯仰角越界或旋转非有限"),
    BadPacketsC(Kind.PACKET, "无效快捷栏编号"),
    BadPacketsD(Kind.PACKET, "攻击自己的实体编号"),
    PacketFloodA(Kind.PACKET, "单个服务端周期内检测队列溢出"),

    BlockReachA(Kind.ACTION, "放置时与被点击方块距离过远"),
    BlockReachB(Kind.ACTION, "破坏时与方块距离过远"),
    FastPlaceA(Kind.ACTION, "短时间连续放置方块过多"),
    ScaffoldA(Kind.ACTION, "搭路时点击非法底面或视线偏离支撑方块"),
    ScaffoldB(Kind.ACTION, "脚下连续搭路全程不潜行且保持高速（Sprint Scaffold）"),
    ScaffoldC(Kind.ACTION, "搭路瞬间大幅低头/甩头并快速回正（Silent Rotation）"),
    ScaffoldD(Kind.ACTION, "垂直向上快速搭高（Tower）"),
    ScaffoldE(Kind.ACTION, "搭路 0.0096f 绝对角量化模锁指纹"),
    ScaffoldF(Kind.ACTION, "搭路同帧连放多个方块（MultiPlace）"),
    ScaffoldG(Kind.ACTION, "空中 KeepY/Telly 疾跑搭路或 SafeWalk 定俯仰角不潜行搭路"),
    ScaffoldH(Kind.ACTION, "搭路点击坐标 cursorPosition 校验与机械 1-Tick 边缘潜行脉冲检测"),
    NukerA(Kind.ACTION, "连续破坏方块速率异常"),
    FastBreakA(Kind.ACTION, "同一方块从开始挖掘到破坏的时间过短"),
    FastUseA(Kind.ACTION, "使用食物或药水耗时异常"),
    FastBowA(Kind.ACTION, "弓的蓄力与拉弓时间不符"),
    InventoryA(Kind.ACTION, "容器点击速率异常"),
    InventoryB(Kind.ACTION, "连续转移物品的间隔过于均匀");

    public enum Kind {
        MOVE, ACTION, PACKET
    }

    public final Kind kind;
    public final String description;

    Check(Kind kind, String description) {
        this.kind = kind;
        this.description = description;
    }


    public boolean isCombat() {
        switch (this) {
            case ReachA:
            case HitBoxA:
            case BacktrackA:
            case FakeLagA:
            case KillAuraA:
            case KillAuraB:
            case KillAuraC:
            case AimA:
            case AimB:
            case AimC:
            case AimD:
            case AimE:
            case AimF:
            case AimG:
            case AimH:
            case AimI:
            case AimJ:
            case AimK:
            case AimL:
            case AimM:
            case AimN:
            case AutoClickerA:
            case AutoClickerB:
            case NoSwingA:
                return true;
            default:
                return false;
        }
    }

    public boolean supportsMitigate() {
        return kind != Kind.PACKET || isCombat();
    }

    public static Check find(String name) {
        for (Check check : values()) {
            if (check.name().equalsIgnoreCase(name)) {
                return check;
            }
        }
        return null;
    }
}
