# -*- coding: utf-8 -*-
"""生成健身计划功能性测验素材库。

不是随机数据：每个 persona 是一个有故事的真实用户，带明确的「测试点」
（期望看到的正确行为 / 不该出现的错误行为），供核心层遍历断言 + 模拟器注入验证。
"""
import json
from datetime import date, timedelta
from pathlib import Path

OUT = Path(r"tools\testdata\personas")
SEED = json.loads(Path(r"tools\testdata\seed.json").read_text(encoding="utf-8"))
TODAY = date.today().isoformat()
D = lambda n: (date.today() - timedelta(days=n)).isoformat()

# 六个真实用户：覆盖新手/进阶、男女、减脂/增肌、疾病、器械、极端值
PERSONAS = [
    dict(
        id="p01_office_gout",
        name="痛风上班族·老周",
        story="45岁男，久坐，体脂28%，有痛风，器械只有瑜伽垫。想减肚子。",
        profile=dict(gender="MALE", age=45, heightCm=170.0, startWeightKg=88.0,
                     bodyFatPct=28.0, neckCm=None, waistCm=None, hipCm=None,
                     activity="SEDENTARY", experience="BEGINNER", weeklyDays=3,
                     goal="M_SLIM", focus=["WAIST", "BELLY"], equipment=["MAT"],
                     targetWeightKg=0.0, targetBodyFatPct=15.0, ratePct=0.5),
        health=dict(conditions=["痛风"], tabooFoods=["动物内脏", "浓肉汤"], note=""),
        meals=[
            ("啤酒", "饮品", 500, 40.0, 0.0, 16.0, 0.0),  # 命中痛风忌口
            ("炸鸡", "主食", 200, 278.0, 20.0, 15.0, 18.0),
        ],
        workouts=[("全身 A", 12, 180, 12, 20)],
        checkpoints={
            "expect_cardio": "高体脂应给更多有氧（>=20分钟）",
            "expect_avoid": "蛋白推荐不得出现虾/贝类/内脏",
            "expect_taboo_hit": "啤酒必须命中痛风忌口",
            "expect_no_bulk": "不应判为增肌期",
        },
    ),
    dict(
        id="p02_young_athlete",
        name="增肌大学生·小林",
        story="22岁男，体脂12%，常去健身房，目标大肌肉，想系统增肌。",
        profile=dict(gender="MALE", age=22, heightCm=178.0, startWeightKg=68.0,
                     bodyFatPct=12.0, neckCm=None, waistCm=None, hipCm=None,
                     activity="HIGH", experience="INTERMEDIATE", weeklyDays=5,
                     goal="M_MUSCULAR", focus=["STRENGTH", "CHEST", "ARMS"],
                     equipment=["BARBELL", "DUMBBELL", "BENCH", "MACHINE"],
                     targetWeightKg=0.0, targetBodyFatPct=10.0, ratePct=0.75),
        health=dict(conditions=[], tabooFoods=[], note=""),
        meals=[("鸡胸肉", "蛋白质", 200, 165.0, 31.0, 0.0, 3.6)],
        workouts=[("推 A", 60, 320, 24, 24)],
        checkpoints={
            "expect_bulk": "体脂低于目标应判增肌期",
            "expect_cardio_zero": "增肌期不应安排额外有氧",
            "expect_compound": "计划应含复合动作",
        },
    ),
    dict(
        id="p03_postpartum",
        name="产后恢复·陈妈妈",
        story="32岁女，体脂26%，孕期记录，肾结石史。想恢复体态。",
        profile=dict(gender="FEMALE", age=32, heightCm=163.0, startWeightKg=68.0,
                     bodyFatPct=26.0, neckCm=None, waistCm=None, hipCm=None,
                     activity="LIGHT", experience="BEGINNER", weeklyDays=2,
                     goal="F_TONED", focus=["WAIST", "BACK"], equipment=["BAND", "MAT"],
                     targetWeightKg=0.0, targetBodyFatPct=20.0, ratePct=0.5),
        health=dict(conditions=["孕期", "肾病"], tabooFoods=["生鱼片"], note=""),
        meals=[("三文鱼", "蛋白质", 100, 208.0, 20.0, 0.0, 13.0)],
        workouts=[("全身 A", 25, 120, 9, 15)],
        checkpoints={
            "expect_no_alcohol": "必须忌酒精（孕期）",
            "expect_kidney_caution": "蛋白建议应提示按医嘱适量（肾病）",
            "expect_low_days": "每周2天应生成2个训练日",
        },
    ),
    dict(
        id="p04_hypertension",
        name="高血压阿姨·王姨",
        story="58岁女，体脂32%，高血压，膝盖不好，想瘦腿但怕伤关节。",
        profile=dict(gender="FEMALE", age=58, heightCm=158.0, startWeightKg=78.0,
                     bodyFatPct=32.0, neckCm=None, waistCm=None, hipCm=None,
                     activity="SEDENTARY", experience="BEGINNER", weeklyDays=3,
                     goal="F_SLIM", focus=["LEGS", "CALVES"], equipment=["MAT"],
                     targetWeightKg=0.0, targetBodyFatPct=22.0, ratePct=0.5),
        health=dict(conditions=["高血压"], tabooFoods=["咸菜", "腊肉"], note=""),
        meals=[("咸菜", "蔬菜", 100, 25.0, 1.5, 4.0, 0.5)],
        workouts=[],
        checkpoints={
            "expect_sodium_warn": "高钠食物应被提醒",
            "expect_no_cured_meat": "蛋白推荐不得含腊味/火腿",
            "expect_cut": "体脂远高于目标应判减脂",
        },
    ),
    dict(
        id="p05_no_equipment",
        name="租房徒手党·小何",
        story="26岁男，无器械，体脂20%，想在家练出线条，经常熬夜失眠。",
        profile=dict(gender="MALE", age=26, heightCm=175.0, startWeightKg=72.0,
                     bodyFatPct=20.0, neckCm=None, waistCm=None, hipCm=None,
                     activity="LIGHT", experience="BEGINNER", weeklyDays=3,
                     goal="M_LEAN", focus=["ARMS", "SHOULDERS"], equipment=[],
                     targetWeightKg=0.0, targetBodyFatPct=13.0, ratePct=0.75),
        health=dict(conditions=[], tabooFoods=[], note="长期失眠"),
        meals=[],
        workouts=[],
        checkpoints={
            "expect_bodyweight_only": "计划不得含需器械动作",
            "expect_nonempty": "计划必须有动作（不能空计划）",
            "expect_beginner_sets": "新手组次不应过高",
        },
    ),
    dict(
        id="p06_extreme_underweight",
        name="偏瘦恢复者·小赵",
        story="20岁女，BMI 17，想长点肉，不应给减脂缺口。",
        profile=dict(gender="FEMALE", age=20, heightCm=168.0, startWeightKg=48.0,
                     bodyFatPct=16.0, neckCm=None, waistCm=None, hipCm=None,
                     activity="MODERATE", experience="BEGINNER", weeklyDays=3,
                     goal="F_SLIM", focus=["FULL"], equipment=["DUMBBELL"],
                     targetWeightKg=0.0, targetBodyFatPct=18.0, ratePct=1.0),
        health=dict(conditions=[], tabooFoods=[], note=""),
        meals=[],
        workouts=[],
        checkpoints={
            "expect_no_cut": "BMI<18.5 绝不能判减脂缺口",
            "expect_safety_note": "应给出健康优先提示",
        },
    ),
    dict(
        id="p07_vegetarian",
        name="素食上班族·阿静",
        story="29岁女，素食，体脂24%，想塑形但担心蛋白不够。",
        profile=dict(gender="FEMALE", age=29, heightCm=165.0, startWeightKg=58.0,
                     bodyFatPct=24.0, neckCm=None, waistCm=None, hipCm=None,
                     activity="LIGHT", experience="INTERMEDIATE", weeklyDays=4,
                     goal="F_TONED", focus=["WAIST", "GLUTES"], equipment=["DUMBBELL", "BAND"],
                     targetWeightKg=0.0, targetBodyFatPct=20.0, ratePct=0.5),
        health=dict(conditions=[], tabooFoods=["肉类", "鱼"], note="素食"),
        meals=[("豆腐", "蛋白质", 200, 76.0, 8.0, 1.9, 4.8)],
        workouts=[],
        checkpoints={
            "expect_plan_nonempty": "素食不影响计划生成",
            "expect_taboo_has_meat": "忌口含肉类/鱼类",
        },
    ),
    dict(
        id="p08_shift_worker",
        name="倒班护士·小陈",
        story="31岁女，三班倒，睡眠不足，一直很累，想减脂。",
        profile=dict(gender="FEMALE", age=31, heightCm=160.0, startWeightKg=66.0,
                     bodyFatPct=29.0, neckCm=None, waistCm=None, hipCm=None,
                     activity="HIGH", experience="BEGINNER", weeklyDays=3,
                     goal="F_SLIM", focus=["FULL", "WAIST"], equipment=["MAT", "BAND"],
                     targetWeightKg=0.0, targetBodyFatPct=22.0, ratePct=0.5),
        health=dict(conditions=[], tabooFoods=[], note="长期失眠"),
        meals=[],
        workouts=[],
        checkpoints={
            "expect_tired_branch": "疲劳分支应可降低强度",
            "expect_cut": "体脂高应判减脂",
        },
    ),
    dict(
        id="p09_senior",
        name="退休健身·老吴",
        story="68岁男，高血压+高血脂，想保持活动能力，关节不好。",
        profile=dict(gender="MALE", age=68, heightCm=168.0, startWeightKg=72.0,
                     bodyFatPct=26.0, neckCm=None, waistCm=None, hipCm=None,
                     activity="LIGHT", experience="BEGINNER", weeklyDays=2,
                     goal="M_SLIM", focus=["FULL", "NECK"], equipment=["MAT", "BAND"],
                     targetWeightKg=0.0, targetBodyFatPct=20.0, ratePct=0.5),
        health=dict(conditions=["高血压", "高血脂"], tabooFoods=["肥肉", "腌菜"], note=""),
        meals=[("肥肉", "蛋白质", 100, 518.0, 9.0, 0.0, 54.0)],
        workouts=[],
        checkpoints={
            "expect_two_conditions": "多病共存应都出现在推荐里",
            "expect_joint_branch": "关节痛分支可用",
            "expect_low_weekly": "每周2天应只排2天",
        },
    ),
    dict(
        id="p10_diabetes_obese",
        name="糖尿病减重·老马",
        story="52岁男，BMI 32，糖尿病，久坐，想控糖减重。",
        profile=dict(gender="MALE", age=52, heightCm=172.0, startWeightKg=95.0,
                     bodyFatPct=33.0, neckCm=None, waistCm=None, hipCm=None,
                     activity="SEDENTARY", experience="BEGINNER", weeklyDays=3,
                     goal="M_SLIM", focus=["FULL", "BELLY"], equipment=["MAT"],
                     targetWeightKg=0.0, targetBodyFatPct=22.0, ratePct=0.5),
        health=dict(conditions=["糖尿病", "高血脂"], tabooFoods=["含糖饮料", "甜点"], note=""),
        meals=[("奶茶", "饮品", 500, 70.0, 1.0, 12.0, 2.0)],
        workouts=[],
        checkpoints={
            "expect_cut_gentle": "BMI 32 应判减脂但缺口不激进",
            "expect_diabetes_avoid": "糖尿病忌含糖饮料",
            "expect_sodium": "高钠需留意",
        },
    ),
]

FOOD_LOOKUP = {
    # name: (category, kcal/100, protein, carb, fat, sodium mg)
    "啤酒": ("饮品", 40.0, 0.0, 16.0, 0.0, 5.0),
    "炸鸡": ("主食", 278.0, 20.0, 15.0, 18.0, 900.0),
    "鸡胸肉": ("蛋白质", 165.0, 31.0, 0.0, 3.6, 74.0),
    "三文鱼": ("蛋白质", 208.0, 20.0, 0.0, 13.0, 59.0),
    "咸菜": ("蔬菜", 25.0, 1.5, 4.0, 0.5, 2100.0),
    "豆腐": ("蛋白质", 76.0, 8.0, 1.9, 4.8, 7.0),
    "肥肉": ("蛋白质", 518.0, 9.0, 0.0, 54.0, 40.0),
    "奶茶": ("饮品", 70.0, 1.0, 12.0, 2.0, 30.0),
}


def meal_entry(food, grams):
    cat, kcal, p, c, f, na = FOOD_LOOKUP[food]
    ratio = grams / 100.0
    return dict(id=f"m_{food}_{grams}", date=TODAY, foodId="test", name=food,
                meal="LUNCH", grams=grams, kcal=kcal * ratio, protein=p * ratio,
                carb=c * ratio, fat=f * ratio)


def build(persona):
    d = json.loads(json.dumps(SEED))  # deep copy
    prof = d["profile"]
    prof.update(persona["profile"])
    # 目标体重：按目标身材/体脂常识设定，而不是一律减 8%
    # （素材库第一版统一 *0.92，导致增肌与偏瘦用户目标体重反而更低，被常识校验抓出）
    w = prof["startWeightKg"]
    h = prof["heightCm"] / 100.0
    bmi = w / (h * h)
    goal = prof["goal"]
    if prof["targetWeightKg"] > 0:
        pass  # 角色卡里显式指定的优先
    elif bmi < 18.5 or goal in ("M_MUSCULAR",):
        prof["targetWeightKg"] = round(w * 1.08, 1)  # 偏瘦/增肌：上浮
    else:
        # 减脂：按目标体脂反算（去脂体重守恒）
        lbm = w * (1 - prof["bodyFatPct"] / 100.0)
        prof["targetWeightKg"] = round(lbm / (1 - prof["targetBodyFatPct"] / 100.0), 1)
    # 清空历史，只留本角色数据
    d["version"] = 2
    # 计划天数必须与 weeklyDays 一致，否则素材自相矛盾（第一版 2 练的角色带着 4 天计划）
    days = d.get("plan", {}).get("days", [])
    want = max(2, min(6, int(prof["weeklyDays"])))
    if days:
        trimmed = days[:want]
        for i, day in enumerate(trimmed):
            day["index"] = i
        d["plan"]["days"] = trimmed
        d["plan"]["cycleStartDate"] = D(0)
        d["plan"]["cycleIndex"] = 1
        d["plan"]["skippedDates"] = []
    d["meals"] = [meal_entry(n, g) for n, _, g, *_ in persona["meals"]]
    d["logs"] = [
        dict(date=D(0), weightKg=prof["startWeightKg"], bodyFatPct=prof["bodyFatPct"],
             waistCm=None, note="素材初始", source="manual"),
        dict(date=D(1), weightKg=prof["startWeightKg"] + 0.4,
             bodyFatPct=prof["bodyFatPct"] + 0.2, waistCm=None, note="", source="manual"),
    ]
    d["workouts"] = [
        dict(id=f"w{i}", date=D(0), dayIndex=i, title=t, minutes=mi, kcal=k,
             doneSets=ds, totalSets=ts, source="manual")
        for i, (t, mi, k, ds, ts) in enumerate(persona["workouts"])
    ]
    d["healthProfile"] = persona["health"]
    d["tabooReminded"] = []
    d["draft"] = None
    d["undoableWorkoutIds"] = []
    d["dailyActivity"] = [dict(date=TODAY, sleepH=7.0 if "失眠" in persona["health"]["note"] else 8.0,
                               workStudyH=8.0, choresH=1.5, leisureH=3.0, steps=0,
                               source="estimate")]
    d["waterMl"] = 0
    # 写文件：一份 AppData 状态 + 一份角色卡（人读的）
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"{persona['id']}.json").write_text(
        json.dumps(d, ensure_ascii=False, indent=2), encoding="utf-8")
    card = {k: v for k, v in persona.items() if k != "meals"}
    card["meals"] = [m[0] for m in persona["meals"]]
    (OUT / f"{persona['id']}.card.json").write_text(
        json.dumps(card, ensure_ascii=False, indent=2), encoding="utf-8")
    return persona["id"]


if __name__ == "__main__":
    ids = [build(p) for p in PERSONAS]
    print("generated:", len(ids))
    for i in ids:
        print("  ", i)
