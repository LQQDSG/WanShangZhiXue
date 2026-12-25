package com.wanshang.zhixue.ime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight built-in Chinese Pinyin & T9 9-key dictionary for smartwatches
 * that lack a usable Chinese system IME. Supports real syllable matching and
 * Hanzi candidate conversion (zero external dependencies, low RAM).
 */
public final class PinyinDictionary {

    private static final Map<String, String> SYLLABLE_MAP = new LinkedHashMap<>();
    private static final Map<String, List<String>> T9_INDEX = new LinkedHashMap<>();

    static {
        // Common Mandarin syllables mapped to high-frequency Chinese characters
        put("a", "啊阿呵");
        put("ai", "爱矮挨哀艾埃");
        put("an", "安按案暗岸氨");
        put("ang", "昂");
        put("ao", "奥凹熬傲");
        put("ba", "把吧八爸拔巴罢坝");
        put("bai", "白百摆败拜柏");
        put("ban", "半办版班般板搬伴");
        put("bang", "帮棒旁绑");
        put("bao", "包保报宝薄抱爆暴饱");
        put("bei", "被北倍备背杯悲贝");
        put("ben", "本奔苯笨");
        put("beng", "崩蹦泵");
        put("bi", "比必笔闭壁毕避币鼻");
        put("bian", "变边便编遍辨辩扁");
        put("biao", "表标");
        put("bie", "别憋");
        put("bin", "宾滨");
        put("bing", "并病冰兵饼丙");
        put("bo", "波博播玻璃伯薄");
        put("bu", "不部步布补捕");
        put("ca", "擦");
        put("cai", "才采彩菜猜材财");
        put("can", "参残餐灿");
        put("cang", "藏仓苍");
        put("cao", "草操槽曹");
        put("ce", "测侧策册");
        put("ceng", "层曾");
        put("cha", "差查插茶察叉");
        put("chai", "拆柴");
        put("chan", "产单缠蝉");
        put("chang", "长常场厂唱尝畅");
        put("chao", "超朝潮抄炒");
        put("che", "车撤彻");
        put("chen", "沉陈尘晨称衬");
        put("cheng", "成程称乘城承诚盛");
        put("chi", "吃持尺迟池齿赤翅");
        put("chong", "重充冲虫崇");
        put("chou", "抽愁丑臭稠");
        put("chu", "出初处除触储础楚");
        put("chuan", "传穿船串川");
        put("chuang", "窗创床闯");
        put("chui", "垂吹锤");
        put("chun", "春纯唇醇");
        put("ci", "次此词磁辞刺瓷");
        put("cong", "从聪丛匆");
        put("cu", "粗促醋簇");
        put("cuan", "窜");
        put("cui", "脆催翠");
        put("cun", "存村寸");
        put("cuo", "错措搓");
        put("da", "大打达答搭");
        put("dai", "带代待袋戴呆贷");
        put("dan", "但单担蛋淡弹氮丹");
        put("dang", "当党挡档荡");
        put("dao", "到道导倒岛刀稻盗");
        put("de", "的得德");
        put("deng", "等灯登邓");
        put("di", "的地第低底递弟敌滴");
        put("dian", "点电典店垫碘淀");
        put("diao", "调掉吊雕钓");
        put("die", "跌叠蝶爹");
        put("ding", "定顶订丁钉");
        put("diu", "丢");
        put("dong", "动东冬懂洞冻");
        put("dou", "都斗豆抖陡");
        put("du", "度读独毒堵肚杜渡");
        put("duan", "段短断端锻");
        put("dui", "对队堆兑");
        put("dun", "顿吨盾蹲钝");
        put("duo", "多夺朵躲惰");
        put("e", "额俄饿恶鹅");
        put("en", "嗯恩");
        put("er", "二而儿尔耳");
        put("fa", "发法罚乏阀");
        put("fan", "反翻繁范饭犯凡返");
        put("fang", "方放防房访仿妨");
        put("fei", "非飞费肺废肥沸");
        put("fen", "分份粉纷奋愤酚");
        put("feng", "风封峰丰缝蜂锋");
        put("fo", "佛");
        put("fou", "否");
        put("fu", "复副负服附符幅福付父扶浮富");
        put("ga", "嘎");
        put("gai", "改该盖概钙");
        put("gan", "感干甘赶敢肝杆");
        put("gang", "刚钢纲港缸");
        put("gao", "高告搞稿膏");
        put("ge", "个各格歌割哥隔革铬");
        put("gei", "给");
        put("gen", "根跟");
        put("geng", "更耕梗");
        put("gong", "工公功共供攻宫弓汞");
        put("gou", "构够购沟狗勾");
        put("gu", "古固故估股骨谷鼓顾");
        put("gua", "挂瓜刮寡");
        put("guai", "怪拐乖");
        put("guan", "关观管官惯贯馆冠");
        put("guang", "光广逛");
        put("gui", "规贵归轨硅鬼桂");
        put("gun", "滚棍");
        put("guo", "国过果锅郭");
        put("ha", "哈");
        put("hai", "还海害孩亥");
        put("han", "含寒汉汗旱函喊");
        put("hang", "行航杭");
        put("hao", "好号毫耗豪");
        put("he", "和合何河核荷喝盒赫");
        put("hei", "黑嘿");
        put("hen", "很狠恨痕");
        put("heng", "横恒衡哼");
        put("hong", "红宏洪轰虹");
        put("hou", "后候厚猴喉");
        put("hu", "互护呼湖胡虎弧户忽");
        put("hua", "化画话花划滑华");
        put("huai", "坏怀淮");
        put("huan", "环换缓欢还幻患");
        put("huang", "黄慌皇荒晃");
        put("hui", "会回汇灰挥毁辉慧");
        put("hun", "混婚魂昏");
        put("huo", "或活火获货祸");
        put("ji", "几及级极记计既即机基积集季急激剂继");
        put("jia", "加家价假架甲钾夹佳");
        put("jian", "间见件建简减检碱渐尖剪坚肩");
        put("jiang", "将讲降江奖姜浆");
        put("jiao", "交教较角叫脚胶焦轿");
        put("jie", "解结接节界借阶街截介");
        put("jin", "进近今金仅紧尽津禁筋");
        put("jing", "经精京静镜境净径警晶竞");
        put("jiong", "窘");
        put("jiu", "就九久究旧救酒纠");
        put("ju", "具据局举句距居聚剧矩巨拒");
        put("juan", "卷捐倦圈");
        put("jue", "决绝觉掘爵");
        put("jun", "均军菌君俊");
        put("ka", "卡咖");
        put("kai", "开凯慨");
        put("kan", "看刊勘砍");
        put("kang", "抗康慷");
        put("kao", "考靠烤");
        put("ke", "可科课克刻客壳颗渴");
        put("ken", "肯恳啃");
        put("keng", "坑");
        put("kong", "空控恐孔");
        put("kou", "口扣");
        put("ku", "苦库哭酷枯");
        put("kua", "跨夸");
        put("kuai", "快块筷会");
        put("kuan", "宽款");
        put("kuang", "况矿框狂旷");
        put("kui", "亏愧溃");
        put("kun", "困昆捆");
        put("kuo", "扩括阔");
        put("la", "拉啦蜡辣");
        put("lai", "来赖莱");
        put("lan", "蓝兰懒拦览篮烂");
        put("lang", "浪朗狼廊");
        put("lao", "老劳牢捞");
        put("le", "了乐勒");
        put("lei", "类累雷泪垒");
        put("leng", "冷棱");
        put("li", "理力立里例离利历丽粒礼李励厘");
        put("lian", "连联练脸链廉恋");
        put("liang", "两量亮良凉粮梁辆");
        put("liao", "料了聊疗辽");
        put("lie", "列裂烈猎劣");
        put("lin", "林临邻磷淋");
        put("ling", "零另领令灵龄铃凌");
        put("liu", "六流留硫刘柳");
        put("long", "龙隆笼拢");
        put("lou", "楼漏露");
        put("lu", "路录陆露炉鹿鲁绿");
        put("lv", "率绿律滤旅铝屡");
        put("luan", "乱卵");
        put("lue", "略掠");
        put("lun", "论轮伦");
        put("luo", "落罗逻螺络洛");
        put("ma", "吗妈马码麻骂");
        put("mai", "买卖麦脉迈埋");
        put("man", "满慢漫曼");
        put("mang", "忙盲茫芒");
        put("mao", "毛冒贸猫帽矛茂");
        put("me", "么");
        put("mei", "没每美煤镁酶梅妹眉");
        put("men", "们门闷");
        put("meng", "梦猛蒙盟锰");
        put("mi", "米密秘迷蜜谜");
        put("mian", "面免棉眠绵勉");
        put("miao", "秒描妙苗庙");
        put("mie", "灭蔑");
        put("min", "民敏皿闽");
        put("ming", "明名命鸣铭");
        put("mo", "模末摩膜磨莫墨默");
        put("mou", "某谋");
        put("mu", "目木母幕牧亩慕");
        put("na", "那哪拿纳钠");
        put("nai", "耐奶乃奈");
        put("nan", "难南男");
        put("nang", "囊");
        put("nao", "脑闹恼");
        put("ne", "呢");
        put("nei", "内");
        put("neng", "能");
        put("ni", "你逆泥拟尼腻");
        put("nian", "年念粘碾");
        put("niang", "娘酿");
        put("niao", "鸟尿");
        put("nie", "捏镍");
        put("nin", "您");
        put("ning", "凝宁拧");
        put("niu", "牛扭纽");
        put("nong", "农浓弄");
        put("nu", "努怒奴");
        put("nv", "女");
        put("nuan", "暖");
        put("nuo", "诺挪");
        put("o", "哦欧");
        put("ou", "欧偶呕");
        put("pa", "怕爬帕");
        put("pai", "排拍派牌");
        put("pan", "判盘盼攀");
        put("pang", "旁胖庞");
        put("pao", "跑抛泡炮袍");
        put("pei", "配培赔陪佩");
        put("pen", "喷盆");
        put("peng", "碰朋膨棚捧");
        put("pi", "批皮匹疲辟啤脾");
        put("pian", "片偏篇骗");
        put("piao", "票飘漂");
        put("pie", "撇");
        put("pin", "品频拼贫聘");
        put("ping", "平评屏凭瓶苹");
        put("po", "破坡迫颇泼");
        put("pou", "剖");
        put("pu", "普谱铺扑瀑葡萄");
        put("qi", "其起七气期齐奇器启汽企弃妻棋");
        put("qia", "恰卡掐");
        put("qian", "前千签浅潜迁牵欠铅谦");
        put("qiang", "强墙抢枪腔");
        put("qiao", "桥巧敲悄乔翘");
        put("qie", "且切窃茄");
        put("qin", "亲勤侵琴禽秦");
        put("qing", "请清轻情氢青晴庆倾");
        put("qiong", "穷琼");
        put("qiu", "求球秋丘");
        put("qu", "去区取曲趣驱趋渠");
        put("quan", "全权圈泉劝拳");
        put("que", "确缺却雀");
        put("qun", "群裙");
        put("ran", "然燃染");
        put("rang", "让壤嚷");
        put("rao", "绕扰");
        put("re", "热惹");
        put("ren", "人认任忍仁韧");
        put("reng", "仍扔");
        put("ri", "日");
        put("rong", "容融溶荣绒");
        put("rou", "肉柔揉");
        put("ru", "如入乳儒辱");
        put("ruan", "软");
        put("rui", "锐瑞");
        put("run", "润闰");
        put("ruo", "若弱");
        put("sa", "撒洒萨");
        put("sai", "赛塞");
        put("san", "三散伞");
        put("sang", "丧桑");
        put("sao", "扫骚嫂");
        put("se", "色涩瑟");
        put("sen", "森");
        put("sha", "沙杀纱傻刹");
        put("shai", "晒筛");
        put("shan", "山善闪删扇衫擅");
        put("shang", "上商伤尚赏");
        put("shao", "少烧稍哨绍");
        put("she", "设社射涉舍摄蛇舌");
        put("shen", "什深身神审伸甚慎申");
        put("sheng", "生声省升胜剩盛圣绳");
        put("shi", "是时十使实事式识示世师史试室石施食湿视失势");
        put("shou", "手受收首守售瘦兽");
        put("shu", "数书树属术输熟述束竖鼠舒疏");
        put("shua", "刷耍");
        put("shuai", "衰率帅摔");
        put("shuan", "栓拴");
        put("shuang", "双爽霜");
        put("shui", "水谁税睡");
        put("shun", "顺瞬");
        put("shuo", "说硕");
        put("si", "四思死丝私司似斯");
        put("song", "送松宋颂耸");
        put("sou", "搜艘");
        put("su", "速素诉苏塑宿肃");
        put("suan", "算酸蒜");
        put("sui", "虽随岁碎穗");
        put("sun", "损孙笋");
        put("suo", "所缩锁索");
        put("ta", "他它她塔踏塌");
        put("tai", "太台态抬泰胎");
        put("tan", "碳谈探弹坦叹炭滩");
        put("tang", "糖汤堂躺唐趟");
        put("tao", "套讨逃陶桃涛");
        put("te", "特");
        put("teng", "腾疼藤");
        put("ti", "题体提替梯踢蹄");
        put("tian", "天田填添甜");
        put("tiao", "条调跳挑");
        put("tie", "铁贴帖");
        put("ting", "听停挺庭厅");
        put("tong", "同通统痛铜筒童");
        put("tou", "头投透偷");
        put("tu", "图土突途涂徒吐兔");
        put("tuan", "团");
        put("tui", "推退腿褪");
        put("tun", "吞屯");
        put("tuo", "脱托拖妥椭拓");
        put("wa", "挖瓦娃蛙哇");
        put("wai", "外歪");
        put("wan", "完万晚玩弯碗顽");
        put("wang", "网王望往忘旺亡");
        put("wei", "为位未微维围伟危尾味卫唯委谓胃");
        put("wen", "文问温稳闻吻纹");
        put("weng", "翁嗡");
        put("wo", "我握卧窝");
        put("wu", "无五物误务武舞午屋污雾乌");
        put("xi", "系西习细析喜吸息稀洗戏希膝熄");
        put("xia", "下夏吓狭霞虾峡");
        put("xian", "现先线限显险鲜县献弦腺");
        put("xiang", "相想向象项像响详箱香乡享");
        put("xiao", "小效消笑校销晓肖削硝");
        put("xie", "写些斜解协鞋血谢械卸屑");
        put("xin", "新心信辛锌欣薪");
        put("xing", "行形性星兴醒姓幸型");
        put("xiong", "雄兄胸熊凶");
        put("xiu", "修休秀袖锈嗅");
        put("xu", "需须序虚续许蓄徐叙");
        put("xuan", "选旋宣悬玄");
        put("xue", "学雪血削穴");
        put("xun", "寻循迅训讯旬");
        put("ya", "压亚牙雅押呀鸭");
        put("yan", "研言严演验盐眼沿烟岩延颜厌燕");
        put("yang", "样阳氧养扬洋央仰羊");
        put("yao", "要药摇咬腰邀遥耀");
        put("ye", "也业页夜叶液野爷");
        put("yi", "一以已意易义移艺议益异医依衣疑仪亿乙遗译");
        put("yin", "因引音银阴印饮隐");
        put("ying", "应影英硬营迎赢婴");
        put("yo", "哟");
        put("yong", "用永拥勇涌泳");
        put("you", "有由又右优油游友犹幼诱");
        put("yu", "于与语余育预遇鱼雨域宇玉愈欲羽");
        put("yuan", "元原圆远院源员愿园援");
        put("yue", "月约越乐跃阅");
        put("yun", "运云匀允孕蕴");
        put("za", "杂砸扎");
        put("zai", "在再载灾栽宰");
        put("zan", "赞暂咱");
        put("zang", "脏藏葬");
        put("zao", "造早噪燥皂枣遭");
        put("ze", "则责择泽");
        put("zei", "贼");
        put("zen", "怎");
        put("zeng", "增曾赠");
        put("zha", "扎炸渣闸眨");
        put("zhai", "窄摘债宅");
        put("zhan", "展站占战粘斩");
        put("zhang", "长张章涨掌账障丈");
        put("zhao", "找照着召赵兆罩");
        put("zhe", "这着者折遮哲蔗");
        put("zhen", "真针震阵镇诊振珍");
        put("zheng", "正证整争政症征蒸挣");
        put("zhi", "之只知直制质指值至治支纸志植脂执滞");
        put("zhong", "中重种众终钟忠肿");
        put("zhou", "周轴洲舟州昼皱");
        put("zhu", "主注助住柱著筑煮逐猪珠");
        put("zhua", "抓爪");
        put("zhuan", "转专砖赚撰");
        put("zhuang", "装状撞壮庄桩");
        put("zhui", "追锥坠缀");
        put("zhun", "准");
        put("zhuo", "桌着捉琢");
        put("zi", "子自字资紫仔姿滋");
        put("zong", "总纵宗综棕踪");
        put("zou", "走奏揍");
        put("zu", "组足阻族祖租卒");
        put("zuan", "钻");
        put("zui", "最嘴罪醉");
        put("zun", "尊遵");
        put("zuo", "做作坐左座昨");

        // Build T9 digit-sequence index
        for (String syllable : SYLLABLE_MAP.keySet()) {
            String digits = toT9Digits(syllable);
            List<String> list = T9_INDEX.get(digits);
            if (list == null) {
                list = new ArrayList<>();
                T9_INDEX.put(digits, list);
            }
            list.add(syllable);
        }
    }

    private PinyinDictionary() {}

    private static void put(String syllable, String chars) {
        SYLLABLE_MAP.put(syllable, chars);
    }

    public static String toT9Digits(String pinyin) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pinyin.length(); i++) {
            char c = Character.toLowerCase(pinyin.charAt(i));
            if (c >= 'a' && c <= 'c') sb.append('2');
            else if (c >= 'd' && c <= 'f') sb.append('3');
            else if (c >= 'g' && c <= 'i') sb.append('4');
            else if (c >= 'j' && c <= 'l') sb.append('5');
            else if (c >= 'm' && c <= 'o') sb.append('6');
            else if (c >= 'p' && c <= 's') sb.append('7');
            else if (c >= 't' && c <= 'v') sb.append('8');
            else if (c >= 'w' && c <= 'z') sb.append('9');
        }
        return sb.toString();
    }

    /**
     * Returns matching Pinyin syllables for a T9 digit string (exact matches first, then prefix matches).
     */
    public static List<String> getMatchingSyllablesForT9(String digits) {
        if (digits == null || digits.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        List<String> exact = T9_INDEX.get(digits);
        if (exact != null) {
            result.addAll(exact);
        }
        for (Map.Entry<String, List<String>> entry : T9_INDEX.entrySet()) {
            if (entry.getKey().startsWith(digits) && !entry.getKey().equals(digits)) {
                for (String s : entry.getValue()) {
                    if (!result.contains(s)) {
                        result.add(s);
                        if (result.size() >= 12) {
                            return result;
                        }
                    }
                }
            }
        }
        return result;
    }

    /**
     * Returns Chinese candidate characters for a given Pinyin syllable.
     */
    public static List<String> getCandidatesForSyllable(String syllable) {
        if (syllable == null || syllable.isEmpty()) {
            return Collections.emptyList();
        }
        String chars = SYLLABLE_MAP.get(syllable);
        if (chars == null) {
            return Collections.emptyList();
        }
        List<String> out = new ArrayList<>(chars.length());
        for (int i = 0; i < chars.length(); i++) {
            out.add(String.valueOf(chars.charAt(i)));
        }
        return out;
    }
}
