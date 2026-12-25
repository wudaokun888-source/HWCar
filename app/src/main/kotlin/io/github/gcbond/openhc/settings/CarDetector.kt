package io.github.gcbond.openhc.settings

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.os.Build
import android.provider.Settings

/**
 * 装到车机上之后猜一下这台车是什么品牌。
 *
 * 车机本身就是一台安卓设备，能拿到的线索有四类，全部只读、不申请新权限：
 * 1. Build.*：厂商、品牌、型号、设备代号，车机厂写进去的；
 * 2. 系统属性 ro.product.*：很多车机在这里写车型代码（比如 CT6）；
 * 3. 蓝牙本机名：车机常把车名当蓝牙名（"Cadillac CT6"）；
 * 4. 系统设置里的设备名。
 *
 * 只要命中了品牌词就给出建议车型；命不中就说没识别出来，交给用户手选，绝不瞎猜。
 */
object CarDetector {

    data class Result(
        val profile: CarProfile?,
        val evidence: List<String>,
        val raw: String,
    ) {
        val matched: Boolean get() = profile != null
    }

    /** 一条品牌规则：品牌名、英文/代号关键词、车型代码到车型 id 的映射。 */
    private class Rule(
        val brand: String,
        val tokens: List<String>,
        val models: List<Pair<String, String>> = emptyList(),
    )

    private val RULES = listOf(
        Rule(
            "凯迪拉克",
            listOf("cadillac", "cue", "lyriq", "escalade", "optiq", "vistiq"),
            listOf(
                "ct6" to "cadillac_ct6", "ct5" to "cadillac_ct5", "ct4" to "cadillac_ct4",
                "xt6" to "cadillac_xt6", "xt5" to "cadillac_xt5", "xt4" to "cadillac_xt4",
                "lyriq" to "cadillac_lyriq", "optiq" to "cadillac_optiq",
                "escalade" to "cadillac_escalade", "vistiq" to "cadillac_vistiq",
            ),
        ),
        Rule("奥迪", listOf("audi", "mmi", "mib"), listOf("a4l" to "audi", "a6l" to "audi", "q5l" to "audi")),
        Rule("比亚迪", listOf("byd", "dilink", "di-link", "比亚迪"), listOf("汉" to "byd", "唐" to "byd", "宋" to "byd", "秦" to "byd")),
        Rule("宝马", listOf("bmw", "idrive"), listOf("3系" to "bmw", "5系" to "bmw", "x3" to "bmw")),
        Rule("别克", listOf("buick", "econnect"), listOf("gl8" to "buick", "君越" to "buick", "昂科威" to "buick")),
        Rule("长安", listOf("changan", "长安", "uni-"), listOf("cs75" to "changan", "uni" to "changan")),
        Rule("奇瑞", listOf("chery", "奇瑞", "exeed", "星途"), listOf("瑞虎" to "chery", "艾瑞泽" to "chery")),
        Rule("雪佛兰", listOf("chevrolet", "chevy", "雪佛兰"), listOf("迈锐宝" to "chevrolet", "探界者" to "chevrolet")),
        Rule("东风", listOf("dongfeng", "aeolus", "东风", "风神"), listOf("奕炫" to "dongfeng")),
        Rule("福特", listOf("ford", "sync+", "福特"), listOf("蒙迪欧" to "ford", "探险者" to "ford", "锐界" to "ford")),
        Rule("吉利", listOf("geely", "gkui", "吉利", "银河"), listOf("星越" to "geely", "博越" to "geely")),
        Rule("长城", listOf("greatwall", "great-wall", "gwm", "haval", "tank", "长城", "哈弗", "坦克"), listOf("哈弗" to "gwm", "坦克" to "gwm")),
        Rule("本田", listOf("honda", "本田"), listOf("雅阁" to "honda", "cr-v" to "honda", "皓影" to "honda")),
        Rule("红旗", listOf("hongqi", "红旗"), listOf("h5" to "hongqi", "hs5" to "hongqi", "h9" to "hongqi")),
        Rule("现代", listOf("hyundai", "现代"), listOf("伊兰特" to "hyundai", "途胜" to "hyundai")),
        Rule("捷途", listOf("jetour", "捷途"), listOf("x70" to "jetour", "大圣" to "jetour")),
        Rule("起亚", listOf("kia", "起亚"), listOf("k5" to "kia", "狮铂拓界" to "kia")),
        Rule("零跑", listOf("leapmotor", "leap", "零跑"), listOf("c11" to "leapmotor", "c01" to "leapmotor")),
        Rule("雷克萨斯", listOf("lexus", "雷克萨斯"), listOf("es" to "lexus", "nx" to "lexus", "rx" to "lexus")),
        Rule("理想", listOf("lixiang", "li auto", "li-auto", "理想"), listOf("l7" to "li", "l8" to "li", "l9" to "li")),
        Rule("林肯", listOf("lincoln", "林肯"), listOf("冒险家" to "lincoln", "航海家" to "lincoln")),
        Rule("领克", listOf("lynk", "领克"), listOf("01" to "lynkco", "03" to "lynkco", "08" to "lynkco")),
        Rule("马自达", listOf("mazda", "马自达"), listOf("阿特兹" to "mazda", "cx-5" to "mazda")),
        Rule("名爵", listOf("名爵", "mg5", "mg6", "mg hs"), listOf("mg5" to "mg", "mg6" to "mg")),
        Rule("蔚来", listOf("nio", "蔚来"), listOf("es6" to "nio", "et5" to "nio", "es8" to "nio")),
        Rule("日产", listOf("nissan", "日产"), listOf("天籁" to "nissan", "奇骏" to "nissan", "轩逸" to "nissan")),
        Rule("欧拉", listOf("ora", "欧拉"), listOf("好猫" to "ora", "闪电猫" to "ora")),
        Rule("小鹏", listOf("xpeng", "小鹏"), listOf("p7" to "xpeng", "g6" to "xpeng", "g9" to "xpeng")),
        Rule("问界", listOf("aito", "问界", "harmonyos cockpit"), listOf("m5" to "aito", "m7" to "aito", "m9" to "aito")),
        Rule("荣威", listOf("roewe", "荣威"), listOf("rx5" to "roewe", "imax8" to "roewe")),
        Rule("特斯拉", listOf("tesla", "特斯拉", "model 3", "model y"), listOf("model 3" to "tesla", "model y" to "tesla")),
        Rule("丰田", listOf("toyota", "丰田"), listOf("凯美瑞" to "toyota", "汉兰达" to "toyota", "rav4" to "toyota")),
        Rule("大众", listOf("volkswagen", "vw ", "大众", "mos "), listOf("迈腾" to "volkswagen", "途观" to "volkswagen", "id." to "volkswagen")),
        Rule("沃尔沃", listOf("volvo", "沃尔沃"), listOf("s60" to "volvo", "xc60" to "volvo", "xc90" to "volvo")),
        Rule("魏牌", listOf("wey", "魏牌", "摩卡", "蓝山"), listOf("摩卡" to "wey", "蓝山" to "wey")),
        Rule("五菱", listOf("wuling", "五菱"), listOf("星辰" to "wuling", "缤果" to "wuling")),
        Rule("极氪", listOf("zeekr", "极氪"), listOf("001" to "zeekr", "007" to "zeekr")),
        Rule("广汽传祺", listOf("trumpchi", "传祺"), listOf("影豹" to "gac", "gs8" to "gac", "m8" to "gac")),
        Rule("广汽埃安", listOf("aion", "埃安"), listOf("aion" to "gac_aion")),
    )

    /** 跑一次识别。纯读，不弹权限框、不改任何设置。 */
    fun detect(context: Context): Result {
        val sources = LinkedHashMap<String, String>()
        fun put(label: String, value: String?) {
            val v = value?.trim().orEmpty()
            if (v.isNotEmpty() && !v.equals("unknown", true) && !v.equals("null", true)) sources[label] = v
        }

        put("厂商", Build.MANUFACTURER)
        put("品牌", Build.BRAND)
        put("型号", Build.MODEL)
        put("设备", Build.DEVICE)
        put("产品", Build.PRODUCT)
        for (key in listOf(
            "ro.product.model", "ro.product.brand", "ro.product.manufacturer",
            "ro.product.name", "ro.product.device", "ro.product.vendor.model",
            "ro.product.vendor.brand", "ro.build.product", "ro.huawei.model",
        )) {
            put(key, prop(key))
        }
        put("蓝牙名", bluetoothName())
        put("设备名", settingValue(context, Settings.Global::class.java, "device_name"))

        val raw = sources.entries.joinToString(" | ") { "${it.key}:${it.value}" }
        val hay = raw.lowercase()

        var brand: String? = null
        var profileId: String? = null
        for (rule in RULES) {
            if (rule.tokens.any { tokenHit(hay, it) }) {
                brand = rule.brand
                profileId = rule.models.firstOrNull { (token, _) -> tokenHit(hay, token) }?.second
                break
            }
        }

        val evidence = sources.entries
            .filter { (_, v) -> v.length <= 48 }
            .take(4)
            .map { (k, v) -> "$k：$v" }
            .toList()

        val profile = when {
            brand == null -> null
            profileId != null -> CarProfiles.ALL.firstOrNull { it.id == profileId }
            else -> CarProfiles.ALL.firstOrNull { it.brand == brand }
        }
        return Result(profile, evidence, raw)
    }

    /** 关键词命中：短的拉丁词（vw、es 这种）要求前后不是字母数字，避免误伤。 */
    private fun tokenHit(hay: String, token: String): Boolean {
        val t = token.lowercase()
        if (t.length >= 4 || !t.all { it.code < 128 }) return hay.contains(t)
        var from = 0
        while (true) {
            val i = hay.indexOf(t, from)
            if (i < 0) return false
            val before = hay.getOrNull(i - 1)
            val after = hay.getOrNull(i + t.length)
            val okBefore = before == null || !before.isLetterOrDigit()
            val okAfter = after == null || !after.isLetterOrDigit()
            if (okBefore && okAfter) return true
            from = i + 1
        }
    }

    private fun prop(key: String): String? = try {
        val clazz = Class.forName("android.os.SystemProperties")
        val get = clazz.getMethod("get", String::class.java)
        get.invoke(null, key) as? String
    } catch (t: Throwable) {
        null
    }

    // 蓝牙名只是线索，取不到就返回 null：SecurityException 由下面的 catch 兜住，
    // 调用方不需要这个权限也能工作。
    @SuppressLint("MissingPermission")
    private fun bluetoothName(): String? = try {
        @Suppress("DEPRECATION")
        BluetoothAdapter.getDefaultAdapter()?.name
    } catch (t: Throwable) {
        null
    }

    private fun settingValue(context: Context, clazz: Class<*>, key: String): String? = try {
        @Suppress("UNCHECKED_CAST")
        val method = clazz.getMethod("getString", android.content.ContentResolver::class.java, String::class.java)
        method.invoke(null, context.contentResolver, key) as? String
    } catch (t: Throwable) {
        null
    }
}
