package io.github.gcbond.openhc.settings

/** 车型的兼容情况，只用来在列表里加个标记，不影响连接逻辑。 */
enum class CarSupport(val label: String) {
    TESTED("已在实车验证"),
    ANDROID("安卓车机，可安装"),
    LIMITED("鸿蒙座舱 / 限制较多"),
}

/**
 * 一台"车机"的档案。HiCar 接收端本身不认车型：只要车机是安卓、能装 APK、蓝牙和 USB / 热点能用就能收，
 * 所以这里的车型只决定界面上的品牌标记和一句备注，不做任何协议分支。
 */
data class CarProfile(
    val id: String,
    val brand: String,
    val model: String,
    val year: String,
    val support: CarSupport,
    val note: String,
) {
    /** 列表里显示的一行：品牌 + 车系 + 年款。 */
    val title: String get() = "$brand $model"

    /** 首页标记上的短名：品牌 + 车系第一个名字，太长的不带上后面的并列车系。 */
    val shortTitle: String
        get() {
            val head = model.substringBefore(" / ").substringBefore("（").takeIf { it.isNotBlank() } ?: model
            return if (head == "未在列表中的车") brand else "$brand $head"
        }

    /** 品牌缩写，画在标记方块里。 */
    val mark: String get() = brand.take(1)
}

/**
 * 车型清单。凯迪拉克排第一（作者自己的车是 2023 款 CT6，只有这台是真机验证过的），
 * 其余按"能装安卓 APK 的主流车机"和"鸿蒙座舱"分组列。没有的车型选默认即可，功能一样。
 */
object CarProfiles {

    const val DEFAULT_ID = "cadillac_ct6"

    /** 凯迪拉克全系，排在最前。 */
    val CADILLAC: List<CarProfile> = listOf(
        CarProfile(
            "cadillac_ct6", "凯迪拉克", "CT6", "2023 款",
            CarSupport.TESTED,
            "作者本人车型，USB 与无线两种连法都已实际验证；车机为安卓系统，可直接侧载安装。",
        ),
        CarProfile(
            "cadillac_ct5", "凯迪拉克", "CT5", "2020 款起",
            CarSupport.ANDROID,
            "车机为安卓系统，可侧载安装；USB 口位于中央扶手箱内。",
        ),
        CarProfile(
            "cadillac_ct4", "凯迪拉克", "CT4", "2020 款起",
            CarSupport.ANDROID,
            "车机为安卓系统，可侧载安装；USB 口位于中央扶手箱内。",
        ),
        CarProfile(
            "cadillac_xt4", "凯迪拉克", "XT4", "2018 款起",
            CarSupport.ANDROID,
            "车机为安卓系统，可侧载安装。",
        ),
        CarProfile(
            "cadillac_xt5", "凯迪拉克", "XT5", "2018 款起",
            CarSupport.ANDROID,
            "车机为安卓系统，可侧载安装。",
        ),
        CarProfile(
            "cadillac_xt6", "凯迪拉克", "XT6", "2019 款起",
            CarSupport.ANDROID,
            "车机为安卓系统，可侧载安装。",
        ),
        CarProfile(
            "cadillac_lyriq", "凯迪拉克", "LYRIQ 锐歌", "2022 款起",
            CarSupport.ANDROID,
            "33 英寸曲面屏，安卓车机，可侧载安装；屏幕很宽，建议横屏全屏使用。",
        ),
        CarProfile(
            "cadillac_optiq", "凯迪拉克", "OPTIQ 傲歌", "2024 款起",
            CarSupport.ANDROID,
            "安卓车机，可侧载安装。",
        ),
        CarProfile(
            "cadillac_escalade", "凯迪拉克", "ESCALADE 凯雷德", "2021 款起",
            CarSupport.ANDROID,
            "大屏安卓车机，可侧载安装。",
        ),
        CarProfile(
            "cadillac_vistiq", "凯迪拉克", "VISTIQ", "2025 款起",
            CarSupport.ANDROID,
            "安卓车机，可侧载安装。",
        ),
    )

    /** 其他常见品牌，按品牌拼音排。 */
    val OTHERS: List<CarProfile> = listOf(
        CarProfile("audi", "奥迪", "A4L / A6L / Q5L", "2019 款起", CarSupport.ANDROID, "部分年款为安卓车机，可侧载；MIB 系统需先确认能装第三方 APK。"),
        CarProfile("byd", "比亚迪", "汉 / 唐 / 宋 / 秦（DiLink）", "2019 款起", CarSupport.ANDROID, "DiLink 为开放安卓，可直接安装 APK，兼容性较好。"),
        CarProfile("bmw", "宝马", "3 系 / 5 系 / X3", "2021 款起", CarSupport.ANDROID, "iDrive 7/8 基于安卓，但限制第三方安装，需确认车机是否开放侧载。"),
        CarProfile("buick", "别克", "君越 / 昂科威 / GL8", "2019 款起", CarSupport.ANDROID, "eConnect 安卓车机，可侧载安装。"),
        CarProfile("changan", "长安", "CS75 / UNI 系列", "2020 款起", CarSupport.ANDROID, "梧桐车联安卓车机，可侧载安装。"),
        CarProfile("chery", "奇瑞", "瑞虎 8 / 艾瑞泽", "2020 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("chevrolet", "雪佛兰", "迈锐宝 / 探界者", "2019 款起", CarSupport.ANDROID, "与别克同平台安卓车机，可侧载安装。"),
        CarProfile("dongfeng", "东风", "风神 / 奕炫", "2020 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("ford", "福特", "蒙迪欧 / 探险者 / 锐界", "2020 款起", CarSupport.ANDROID, "SYNC+ 为安卓底层，部分年款限制安装。"),
        CarProfile("geely", "吉利", "星越 L / 博越 / 银河", "2020 款起", CarSupport.ANDROID, "GKUI / 银河 OS 为安卓车机，可侧载安装。"),
        CarProfile("gwm", "长城", "哈弗 H6 / 坦克 300 / 魏牌", "2020 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("honda", "本田", "雅阁 / CR-V / 皓影", "2019 款起", CarSupport.ANDROID, "Honda CONNECT 3.0 为安卓底层，可侧载。"),
        CarProfile("hongqi", "红旗", "H5 / HS5 / H9", "2020 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("hyundai", "现代", "伊兰特 / 途胜", "2020 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("jetour", "捷途", "X70 / 大圣", "2020 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("kia", "起亚", "K5 / 狮铂拓界", "2020 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("leapmotor", "零跑", "C11 / C01", "2021 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("lexus", "雷克萨斯", "ES / NX / RX", "2020 款起", CarSupport.ANDROID, "部分年款为安卓车机，需确认能侧载。"),
        CarProfile("li", "理想", "L7 / L8 / L9", "2022 款起", CarSupport.LIMITED, "车机为深度定制安卓，第三方安装受限；建议走系统自带 HiCar / 手机互联。"),
        CarProfile("lincoln", "林肯", "Z / 冒险家 / 航海家", "2020 款起", CarSupport.ANDROID, "SYNC+ 安卓车机，可侧载安装。"),
        CarProfile("lynkco", "领克", "01 / 03 / 08", "2020 款起", CarSupport.ANDROID, "LYNK OS 安卓车机，可侧载安装。"),
        CarProfile("mazda", "马自达", "阿特兹 / CX-5", "2020 款起", CarSupport.ANDROID, "部分年款为安卓车机，需确认能侧载。"),
        CarProfile("mg", "名爵", "MG5 / MG6 / HS", "2020 款起", CarSupport.ANDROID, "斑马 / 安卓车机，可侧载安装。"),
        CarProfile("nio", "蔚来", "ES6 / ET5 / ES8", "2020 款起", CarSupport.LIMITED, "车机封闭，第三方安装受限；建议使用系统自带互联。"),
        CarProfile("nissan", "日产", "天籁 / 奇骏 / 轩逸", "2020 款起", CarSupport.ANDROID, "部分年款为安卓车机，可侧载。"),
        CarProfile("ora", "欧拉", "好猫 / 闪电猫", "2021 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("xpeng", "小鹏", "P7 / G6 / G9", "2020 款起", CarSupport.LIMITED, "车机封闭，第三方安装受限。"),
        CarProfile("aito", "问界", "M5 / M7 / M9", "2022 款起", CarSupport.LIMITED, "鸿蒙座舱原生支持 HiCar 类互联，不需要装本应用；装了也拿不到车机权限。"),
        CarProfile("roewe", "荣威", "RX5 / iMAX8", "2020 款起", CarSupport.ANDROID, "斑马 / 安卓车机，可侧载安装。"),
        CarProfile("tesla", "特斯拉", "Model 3 / Y", "2019 款起", CarSupport.LIMITED, "车机为封闭 Linux，不能安装安卓应用，本应用无法使用。"),
        CarProfile("toyota", "丰田", "凯美瑞 / 汉兰达 / RAV4", "2020 款起", CarSupport.ANDROID, "部分年款为安卓车机，需确认能侧载。"),
        CarProfile("volkswagen", "大众", "迈腾 / 途观 / ID 系列", "2020 款起", CarSupport.ANDROID, "MOS 为安卓底层，部分年款限制安装。"),
        CarProfile("volvo", "沃尔沃", "S60 / XC60 / XC90", "2020 款起", CarSupport.ANDROID, "安卓 Automotive 车机，可侧载安装。"),
        CarProfile("wey", "魏牌", "摩卡 / 蓝山", "2021 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("wuling", "五菱", "星辰 / 缤果", "2021 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("zeekr", "极氪", "001 / 007 / X", "2021 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("gac", "广汽传祺", "影豹 / GS8 / M8", "2020 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("gac_aion", "广汽埃安", "AION S / Y / V", "2020 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("neta", "哪吒", "U / V / S", "2021 款起", CarSupport.ANDROID, "安卓车机，可侧载安装。"),
        CarProfile("other", "其他车型", "未在列表中的车", "—", CarSupport.ANDROID, "只要车机是安卓、能装 APK，选这个也能正常用，界面只显示通用标记。"),
    )

    val ALL: List<CarProfile> = CADILLAC + OTHERS

    fun byId(id: String?): CarProfile = ALL.firstOrNull { it.id == id } ?: CADILLAC.first()
}
