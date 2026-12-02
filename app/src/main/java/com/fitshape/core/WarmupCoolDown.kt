package com.fitshape.core

import kotlinx.serialization.Serializable

/**
 * 一个热身/拉伸动作。
 * @param isDynamic 动态活动（练前）还是静态保持（练后）
 */
@Serializable
data class Movement(
    val name: String,
    val seconds: Int,
    val howTo: String,
    val isDynamic: Boolean,
)

/**
 * 练前热身。
 *
 * 原则：练前做**动态**活动把目标关节和肌肉叫醒，不做长时间静态拉伸
 * （静态拉伸会短暂降低爆发力）。顺序是「全身升温 → 目标关节活动 → 目标肌群激活」。
 */
object Warmup {

    private val general = listOf(
        Movement("原地踏步 + 摆臂", 90, "站直，交替抬膝到腰高，手臂自然前后摆，呼吸均匀，微微出汗即可。", isDynamic = true),
        Movement("肩绕环", 45, "双臂向前画大圈 10 次，再向后 10 次；动作放慢，感受肩胛骨在动。", isDynamic = true),
        Movement("髋绕环", 45, "双手叉腰，骨盆画圈各 8 次，幅度由小到大，膝盖保持微屈。", isDynamic = true),
    )

    private val lowerActivation = listOf(
        Movement("徒手深蹲（半程）", 60, "双脚与肩同宽，下蹲到大腿约 45°，起身时夹紧臀部，做 12 次。", isDynamic = true),
        Movement("臀桥", 60, "仰卧屈膝，脚掌踩地，抬臀到肩髋膝成一条线，顶点停 1 秒，做 12 次。", isDynamic = true),
        Movement("弓步拉伸走", 60, "向前迈一大步下蹲到前腿膝约 90°，起身换腿，每侧 6 次。", isDynamic = true),
    )

    private val upperActivation = listOf(
        Movement("弹力带/毛巾扩胸", 60, "双手拉住弹力带或毛巾两端，向两侧拉开到胸前打开，做 12 次。", isDynamic = true),
        Movement("墙壁天使", 60, "背靠墙，手臂贴墙上下滑动，全程手肘手腕不离墙，做 10 次。", isDynamic = true),
        Movement("肩胛俯卧撑", 45, "手撑墙或跪姿，只让肩胛骨前后移动，手臂不弯，做 10 次。", isDynamic = true),
    )

    private val pushActivation = listOf(
        Movement("跪姿俯卧撑（半程）", 60, "跪姿撑地，下压到肘约 90° 的一半，做 8 次，找胸肌发力感。", isDynamic = true),
        Movement("弹力带外旋", 45, "大臂贴身体，小臂向外转开，每侧 10 次，唤醒肩袖。", isDynamic = true),
    )

    private val pullActivation = listOf(
        Movement("门框划船（轻阻力）", 60, "抓门框或弹力带，身体后倾，用背部发力把身体拉近，做 10 次。", isDynamic = true),
        Movement("俯身 Y 字抬臂", 45, "屈髋前倾，双臂斜上举成 Y 字，抬起停 1 秒，做 10 次。", isDynamic = true),
    )

    fun forFocus(focus: DayFocus): List<Movement> {
        val specific = when (focus) {
            DayFocus.LOWER, DayFocus.LEGS -> lowerActivation
            DayFocus.UPPER -> upperActivation
            DayFocus.PUSH -> upperActivation + pushActivation
            DayFocus.PULL -> upperActivation + pullActivation
            DayFocus.FULL -> lowerActivation.take(2) + upperActivation.take(2)
        }
        // 控制在 5 分钟上下，避免热身比训练还长
        var budget = 300
        val picked = mutableListOf<Movement>()
        for (m in general + specific) {
            if (budget - m.seconds < 0) continue
            picked += m
            budget -= m.seconds
        }
        return picked
    }

    fun totalSeconds(focus: DayFocus): Int = forFocus(focus).sumOf { it.seconds }
}

/**
 * 练后拉伸。
 *
 * 原则：练后做**静态**保持，每个动作 25–40 秒，到轻微牵拉感即可，不追求疼痛。
 */
object CoolDown {

    private val general = listOf(
        Movement("呼吸放松", 45, "站或坐，吸气 4 秒、呼气 6 秒，重复 5 次，让心率降下来。", isDynamic = false),
        Movement("胸椎伸展", 30, "双手扶后脑，肘向两侧打开，胸口向上打开，保持 30 秒。", isDynamic = false),
        Movement("猫牛式", 30, "四点跪姿，吸气塌腰抬头、呼气拱背低头，来回 6 次，放松整条脊柱。", isDynamic = false),
        Movement("髋屈肌拉伸", 30, "单膝跪地，另一腿在前屈膝，骨盆后倾向前压，每侧 15 秒。", isDynamic = false),
    )

    private val lowerStretch = listOf(
        Movement("股四头肌拉伸", 30, "单脚站立，手抓同侧脚踝贴向臀部，膝盖朝下，每侧 30 秒。", isDynamic = false),
        Movement("腘绳肌拉伸", 30, "坐姿一腿伸直，身体从髋部前倾到大腿后侧有牵拉感，每侧 30 秒。", isDynamic = false),
        Movement("臀部拉伸（4 字）", 30, "仰卧，一腿踝搭在另一腿膝上，抱大腿向胸口拉，每侧 30 秒。", isDynamic = false),
        Movement("小腿拉伸", 30, "手扶墙，后腿伸直脚跟踩地，身体前压，每侧 30 秒。", isDynamic = false),
    )

    private val upperStretch = listOf(
        Movement("胸大肌拉伸", 30, "手扶门框，肘略高于肩，身体向前侧转，每侧 30 秒。", isDynamic = false),
        Movement("背阔肌拉伸", 30, "双手抓横杆或门框，屈髋后坐，把背拉长，保持 30 秒。", isDynamic = false),
        Movement("三头肌拉伸", 30, "一手摸对侧肩胛，另一手轻压手肘，每侧 30 秒。", isDynamic = false),
        Movement("颈部侧屈", 30, "头向一侧轻靠，另一侧肩膀下沉，每侧 15 秒，动作要轻。", isDynamic = false),
    )

    fun forFocus(focus: DayFocus): List<Movement> {
        val specific = when (focus) {
            DayFocus.LOWER, DayFocus.LEGS -> lowerStretch
            DayFocus.UPPER -> upperStretch
            DayFocus.PUSH -> upperStretch + listOf(
                Movement("肩前侧拉伸", 30, "双手在身后交扣，手臂伸直向下向后，胸口打开，保持 30 秒。", isDynamic = false),
            )
            DayFocus.PULL -> upperStretch + listOf(
                Movement("前臂放松", 25, "一手伸直掌心向上，另一手轻拉手指向下，每侧 25 秒。", isDynamic = false),
            )
            DayFocus.FULL -> lowerStretch.take(2) + upperStretch.take(2)
        }
        var budget = 300
        val picked = mutableListOf<Movement>()
        for (m in general + specific) {
            if (budget - m.seconds < 0) continue
            picked += m
            budget -= m.seconds
        }
        return picked
    }

    fun totalSeconds(focus: DayFocus): Int = forFocus(focus).sumOf { it.seconds }
}
