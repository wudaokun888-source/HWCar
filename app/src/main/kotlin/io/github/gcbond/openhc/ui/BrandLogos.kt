package io.github.gcbond.openhc.ui

import io.github.gcbond.openhc.R

/**
 * 品牌车标。按中文品牌名取图（drawable-nodpi 里的 brand_*.png），尺寸统一按 192px 缩放好，
 * 显示时按方块大小等比缩放，不拉伸。没有收录的品牌返回 null，界面回退成首字标记。
 */
internal fun brandLogoRes(brand: String): Int? = when (brand) {
    "凯迪拉克" -> R.drawable.brand_cadillac
    "奥迪" -> R.drawable.brand_audi
    "比亚迪" -> R.drawable.brand_byd
    "宝马" -> R.drawable.brand_bmw
    "别克" -> R.drawable.brand_buick
    "长安" -> R.drawable.brand_changan
    "奇瑞" -> R.drawable.brand_chery
    "雪佛兰" -> R.drawable.brand_chevrolet
    "东风" -> R.drawable.brand_dongfeng
    "福特" -> R.drawable.brand_ford
    "吉利" -> R.drawable.brand_geely
    "长城" -> R.drawable.brand_gwm
    "本田" -> R.drawable.brand_honda
    "红旗" -> R.drawable.brand_hongqi
    "现代" -> R.drawable.brand_hyundai
    "捷途" -> R.drawable.brand_jetour
    "起亚" -> R.drawable.brand_kia
    "零跑" -> R.drawable.brand_leapmotor
    "雷克萨斯" -> R.drawable.brand_lexus
    "理想" -> R.drawable.brand_li
    "林肯" -> R.drawable.brand_lincoln
    "领克" -> R.drawable.brand_lynkco
    "马自达" -> R.drawable.brand_mazda
    "名爵" -> R.drawable.brand_mg
    "蔚来" -> R.drawable.brand_nio
    "日产" -> R.drawable.brand_nissan
    "欧拉" -> R.drawable.brand_ora
    "小鹏" -> R.drawable.brand_xpeng
    "问界" -> R.drawable.brand_aito
    "荣威" -> R.drawable.brand_roewe
    "特斯拉" -> R.drawable.brand_tesla
    "丰田" -> R.drawable.brand_toyota
    "大众" -> R.drawable.brand_volkswagen
    "沃尔沃" -> R.drawable.brand_volvo
    "魏牌" -> R.drawable.brand_wey
    "五菱" -> R.drawable.brand_wuling
    "极氪" -> R.drawable.brand_zeekr
    "广汽传祺" -> R.drawable.brand_trumpchi
    "广汽埃安" -> R.drawable.brand_aion
    else -> null
}
