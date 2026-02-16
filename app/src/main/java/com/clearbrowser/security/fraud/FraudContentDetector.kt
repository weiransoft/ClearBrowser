package com.clearbrowser.security.fraud

import android.content.Context
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import org.json.JSONObject

data class FraudDetectionResult(
    val riskScore: Int,
    val riskLevel: RiskLevel,
    val categories: List<FraudCategory>,
    val matchedPatterns: List<String>,
    val warnings: List<String>,
    val shouldBlock: Boolean
) {
    enum class RiskLevel {
        SAFE, LOW, MEDIUM, HIGH, CRITICAL
    }
}

enum class FraudCategory {
    TELECOM_FRAUD,
    ELDERLY_FRAUD,
    HEALTHCARE_FRAUD,
    INVESTMENT_SCAM,
    PHISHING,
    PSEUDO_SCIENCE,
    FAKE_MEDICINE,
    OVERPRICED_TREATMENT,
    EMOTIONAL_MANIPULATION,
    HIGH_PRESSURE_SALES
}

class FraudContentDetector(
    private val context: Context
) {
    
    private var isInitialized = false
    private var fraudPatterns: Map<FraudCategory, List<FraudPattern>> = emptyMap()
    private var semanticIndicators: Map<FraudCategory, List<String>> = emptyMap()
    
    data class FraudPattern(
        val pattern: String,
        val weight: Int,
        val description: String
    )
    
    suspend fun initialize() {
        if (isInitialized) return
        
        loadFraudPatterns()
        isInitialized = true
        
        DebugLog.d(LogTags.SECURITY) { 
            "FraudContentDetector initialized: ${fraudPatterns.size} categories" 
        }
    }
    
    private fun loadFraudPatterns() {
        fraudPatterns = mapOf(
            FraudCategory.TELECOM_FRAUD to listOf(
                FraudPattern("中奖|领取奖金|获得大奖", 80, "中奖诈骗"),
                FraudPattern("点击链接.*领取|立即领取.*红包", 70, "诱导点击"),
                FraudPattern("验证码.*泄露|告知.*验证码", 90, "验证码诈骗"),
                FraudPattern("银行卡.*异常|账户.*冻结|解冻.*费用", 85, "银行账户诈骗"),
                FraudPattern("公检法|公安局.*调查|涉嫌.*犯罪", 95, "冒充公检法"),
                FraudPattern("洗钱|涉案|配合调查", 90, "涉案诈骗"),
                FraudPattern("安全账户|监管账户|核查账户", 85, "虚假账户"),
                FraudPattern("客服.*退款|订单异常|双倍赔偿", 75, "客服退款诈骗"),
                FraudPattern("刷单.*返利|兼职.*刷单|日赚.*元", 80, "刷单诈骗"),
                FraudPattern("贷款.*无门槛|秒批|免息.*贷款", 70, "贷款诈骗"),
                FraudPattern("投资.*高回报|稳赚不赔|保本保息", 85, "投资诈骗"),
                FraudPattern("代缴社保|代办退休|一次性补缴", 75, "社保代办诈骗"),
                FraudPattern("注销.*账户|影响.*征信|征信.*记录", 80, "征信诈骗")
            ),
            FraudCategory.ELDERLY_FRAUD to listOf(
                FraudPattern("养老.*投资|养老公寓|旅居养老", 80, "养老投资诈骗"),
                FraudPattern("以房养老|房产.*抵押|房屋.*养老", 90, "以房养老诈骗"),
                FraudPattern("保健品.*治疗|包治百病|根治.*病", 85, "保健品诈骗"),
                FraudPattern("免费.*体检|免费.*旅游|免费.*讲座", 70, "免费诱饵"),
                FraudPattern("专家.*推荐|教授.*研制|院士.*成果", 75, "专家背书"),
                FraudPattern("特效药|神药|祖传秘方|宫廷秘方", 85, "虚假药品"),
                FraudPattern("延年益寿|长生不老|返老还童", 80, "虚假功效"),
                FraudPattern("限时.*优惠|仅剩.*名额|最后.*机会", 70, "限时促销"),
                FraudPattern("孝顺.*父母|关爱.*老人|送父母.*礼物", 65, "情感绑架"),
                FraudPattern("黄昏恋|老年.*交友|夕阳红.*婚恋", 75, "黄昏恋诈骗"),
                FraudPattern("代办.*养老金|一次性.*补缴|退休.*代办", 80, "养老金代办诈骗")
            ),
            FraudCategory.HEALTHCARE_FRAUD to listOf(
                FraudPattern("莆田系|莆田.*医院|莆田.*专科", 95, "莆田系医院"),
                FraudPattern("男科.*医院|妇科.*医院|不孕不育.*医院", 70, "专科医院风险"),
                FraudPattern("性病.*治疗|尖锐湿疣|生殖器疱疹", 75, "性病治疗广告"),
                FraudPattern("无痛人流|人流.*手术|终止妊娠", 65, "人流广告"),
                FraudPattern("整形.*美容|美容.*医院|医疗美容", 60, "医美广告"),
                FraudPattern("过度.*检查|过度.*治疗|不必要的.*手术", 80, "过度医疗"),
                FraudPattern("包治.*痊愈|根治.*疾病|永不复发", 85, "虚假疗效"),
                FraudPattern("权威.*专家|顶尖.*医生|国际.*专家", 70, "虚假专家"),
                FraudPattern("纳米.*技术|量子.*治疗|干细胞.*疗法", 75, "伪科学疗法"),
                FraudPattern("免费.*咨询|在线.*问诊|专家.*在线", 65, "诱导咨询"),
                FraudPattern("优惠.*活动|限时.*折扣|治疗.*优惠", 70, "医疗促销"),
                FraudPattern("博大|博爱|仁爱|玛丽|玛丽亚|华夏|华康", 75, "莆田系命名特征")
            ),
            FraudCategory.INVESTMENT_SCAM to listOf(
                FraudPattern("高收益|高回报|年化.*%以上", 80, "高收益承诺"),
                FraudPattern("稳赚不赔|保本保息|零风险", 90, "零风险承诺"),
                FraudPattern("内部.*消息|内幕.*信息|庄家.*操盘", 85, "内幕消息"),
                FraudPattern("老师.*带单|专家.*指导|大师.*推荐", 80, "带单诈骗"),
                FraudPattern("虚拟货币|数字货币|区块链.*投资", 75, "虚拟货币诈骗"),
                FraudPattern("外汇.*交易|期货.*投资|现货.*交易", 75, "金融衍生品诈骗"),
                FraudPattern("原始股|股权.*投资|新三板.*上市", 80, "股权诈骗"),
                FraudPattern("P2P.*理财|网络.*借贷|众筹.*投资", 70, "P2P诈骗"),
                FraudPattern("拉人头|推荐.*奖励|发展.*下线", 85, "传销特征"),
                FraudPattern("静态.*收益|动态.*收益|复利.*滚存", 80, "资金盘特征")
            ),
            FraudCategory.PSEUDO_SCIENCE to listOf(
                FraudPattern("量子.*产品|量子.*养生|量子.*治疗", 85, "量子伪科学"),
                FraudPattern("纳米.*养生|纳米.*保健|纳米.*理疗", 80, "纳米伪科学"),
                FraudPattern("磁疗|远红外|负离子.*保健", 75, "磁疗伪科学"),
                FraudPattern("酸碱体质|碱性.*食物|酸性.*体质", 80, "酸碱体质伪科学"),
                FraudPattern("排毒.*养颜|排毒.*减肥|淋巴.*排毒", 70, "排毒伪科学"),
                FraudPattern("气功.*治病|特异功能|意念.*治疗", 85, "气功伪科学"),
                FraudPattern("水疗.*治病|磁化.*水|能量.*水", 75, "水疗伪科学"),
                FraudPattern("干细胞.*美容|干细胞.*抗衰|干细胞.*保健", 80, "干细胞伪科学"),
                FraudPattern("基因.*检测|基因.*改造|基因.*治疗", 70, "基因伪科学"),
                FraudPattern("诺贝尔.*成果|院士.*推荐|国家.*专利", 75, "虚假荣誉")
            ),
            FraudCategory.HIGH_PRESSURE_SALES to listOf(
                FraudPattern("仅剩.*名额|最后.*机会|错过.*后悔", 75, "稀缺性营销"),
                FraudPattern("限时.*抢购|倒计时|秒杀", 70, "限时营销"),
                FraudPattern("原价.*现价|打.*折|立减.*元", 60, "价格诱惑"),
                FraudPattern("送.*礼品|赠.*大礼包|免费.*赠送", 65, "赠品诱惑"),
                FraudPattern("已.*人购买|好评.*如潮|销量.*领先", 70, "虚假销量"),
                FraudPattern("明星.*代言|名人.*推荐|网红.*推荐", 65, "名人背书"),
                FraudPattern("不满意.*退款|无效.*退款|七天.*退换", 60, "虚假承诺"),
                FraudPattern("货到付款|先验货.*后付款|试用.*满意.*付款", 70, "货到付款陷阱")
            )
        )
        
        semanticIndicators = mapOf(
            FraudCategory.TELECOM_FRAUD to listOf(
                "紧急", "立即", "马上", "速度", "最后期限", "限时",
                "保密", "不要告诉他人", "独自操作", "不要报警"
            ),
            FraudCategory.ELDERLY_FRAUD to listOf(
                "孝顺", "关爱", "陪伴", "晚年", "养老", "健康长寿",
                "子女不在身边", "独居", "空巢"
            ),
            FraudCategory.HEALTHCARE_FRAUD to listOf(
                "根治", "痊愈", "特效", "神医", "秘方", "祖传",
                "无副作用", "纯天然", "百分百有效"
            ),
            FraudCategory.INVESTMENT_SCAM to listOf(
                "躺赚", "暴富", "财务自由", "被动收入", "睡后收入",
                "翻身", "逆袭", "财富自由"
            )
        )
    }
    
    fun analyzeContent(
        url: String?,
        title: String?,
        content: String?,
        metaDescription: String?
    ): FraudDetectionResult {
        val allText = listOfNotNull(url, title, content, metaDescription)
            .joinToString(" ")
        
        if (allText.isBlank()) {
            return FraudDetectionResult(
                riskScore = 0,
                riskLevel = FraudDetectionResult.RiskLevel.SAFE,
                categories = emptyList(),
                matchedPatterns = emptyList(),
                warnings = emptyList(),
                shouldBlock = false
            )
        }
        
        val matchedCategories = mutableSetOf<FraudCategory>()
        val matchedPatterns = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        var totalScore = 0
        
        for ((category, patterns) in fraudPatterns) {
            var categoryScore = 0
            val categoryMatches = mutableListOf<String>()
            
            for (fraudPattern in patterns) {
                try {
                    val regex = Regex(fraudPattern.pattern, RegexOption.IGNORE_CASE)
                    val matches = regex.findAll(allText)
                    val matchCount = matches.count()
                    
                    if (matchCount > 0) {
                        categoryScore += fraudPattern.weight * matchCount
                        categoryMatches.add(fraudPattern.description)
                    }
                } catch (e: Exception) {
                    DebugLog.w(LogTags.SECURITY) { 
                        "Invalid fraud pattern: ${fraudPattern.pattern}" 
                    }
                }
            }
            
            if (categoryScore > 0) {
                matchedCategories.add(category)
                matchedPatterns.addAll(categoryMatches)
                totalScore += categoryScore
                
                when (category) {
                    FraudCategory.TELECOM_FRAUD -> warnings.add("检测到电信诈骗特征，请谨慎操作")
                    FraudCategory.ELDERLY_FRAUD -> warnings.add("检测到针对老年人的诈骗特征，请提醒家人注意")
                    FraudCategory.HEALTHCARE_FRAUD -> warnings.add("检测到医疗诈骗特征，建议前往正规医院就诊")
                    FraudCategory.INVESTMENT_SCAM -> warnings.add("检测到投资诈骗特征，请勿轻信高收益承诺")
                    FraudCategory.PSEUDO_SCIENCE -> warnings.add("检测到伪科学内容，请理性判断")
                    FraudCategory.HIGH_PRESSURE_SALES -> warnings.add("检测到高压销售特征，请冷静思考")
                    else -> {}
                }
            }
        }
        
        totalScore = minOf(totalScore, 100)
        
        val riskLevel = when {
            totalScore >= 80 -> FraudDetectionResult.RiskLevel.CRITICAL
            totalScore >= 60 -> FraudDetectionResult.RiskLevel.HIGH
            totalScore >= 40 -> FraudDetectionResult.RiskLevel.MEDIUM
            totalScore >= 20 -> FraudDetectionResult.RiskLevel.LOW
            else -> FraudDetectionResult.RiskLevel.SAFE
        }
        
        return FraudDetectionResult(
            riskScore = totalScore,
            riskLevel = riskLevel,
            categories = matchedCategories.toList(),
            matchedPatterns = matchedPatterns.distinct(),
            warnings = warnings.distinct(),
            shouldBlock = totalScore >= 80
        )
    }
    
    fun getDetectionScript(): String {
        return """
(function() {
    if (window._cbFraudDetection) return;
    window._cbFraudDetection = true;
    
    var FraudPatterns = {
        telecomFraud: [
            { pattern: /中奖|领取奖金|获得大奖/gi, weight: 80, desc: '中奖诈骗' },
            { pattern: /验证码.*泄露|告知.*验证码/gi, weight: 90, desc: '验证码诈骗' },
            { pattern: /银行卡.*异常|账户.*冻结/gi, weight: 85, desc: '银行账户诈骗' },
            { pattern: /公检法|公安局.*调查|涉嫌.*犯罪/gi, weight: 95, desc: '冒充公检法' },
            { pattern: /安全账户|监管账户/gi, weight: 85, desc: '虚假账户' },
            { pattern: /客服.*退款|订单异常|双倍赔偿/gi, weight: 75, desc: '客服退款诈骗' },
            { pattern: /刷单.*返利|兼职.*刷单/gi, weight: 80, desc: '刷单诈骗' }
        ],
        elderlyFraud: [
            { pattern: /养老.*投资|养老公寓|旅居养老/gi, weight: 80, desc: '养老投资诈骗' },
            { pattern: /以房养老|房产.*抵押/gi, weight: 90, desc: '以房养老诈骗' },
            { pattern: /保健品.*治疗|包治百病/gi, weight: 85, desc: '保健品诈骗' },
            { pattern: /免费.*体检|免费.*旅游|免费.*讲座/gi, weight: 70, desc: '免费诱饵' },
            { pattern: /专家.*推荐|教授.*研制/gi, weight: 75, desc: '专家背书' },
            { pattern: /特效药|神药|祖传秘方/gi, weight: 85, desc: '虚假药品' }
        ],
        healthcareFraud: [
            { pattern: /莆田系|莆田.*医院/gi, weight: 95, desc: '莆田系医院' },
            { pattern: /男科.*医院|妇科.*医院|不孕不育.*医院/gi, weight: 70, desc: '专科医院风险' },
            { pattern: /包治.*痊愈|根治.*疾病/gi, weight: 85, desc: '虚假疗效' },
            { pattern: /纳米.*技术|量子.*治疗/gi, weight: 75, desc: '伪科学疗法' },
            { pattern: /博大|博爱|仁爱|玛丽|玛丽亚/gi, weight: 75, desc: '莆田系命名特征' }
        ],
        investmentScam: [
            { pattern: /高收益|高回报|年化.*%以上/gi, weight: 80, desc: '高收益承诺' },
            { pattern: /稳赚不赔|保本保息|零风险/gi, weight: 90, desc: '零风险承诺' },
            { pattern: /内部.*消息|内幕.*信息/gi, weight: 85, desc: '内幕消息' },
            { pattern: /老师.*带单|专家.*指导/gi, weight: 80, desc: '带单诈骗' },
            { pattern: /虚拟货币|数字货币|区块链.*投资/gi, weight: 75, desc: '虚拟货币诈骗' },
            { pattern: /拉人头|推荐.*奖励|发展.*下线/gi, weight: 85, desc: '传销特征' }
        ],
        pseudoScience: [
            { pattern: /量子.*产品|量子.*养生/gi, weight: 85, desc: '量子伪科学' },
            { pattern: /酸碱体质|碱性.*食物/gi, weight: 80, desc: '酸碱体质伪科学' },
            { pattern: /排毒.*养颜|排毒.*减肥/gi, weight: 70, desc: '排毒伪科学' },
            { pattern: /气功.*治病|特异功能/gi, weight: 85, desc: '气功伪科学' }
        ]
    };
    
    function analyzePage() {
        var results = {
            totalScore: 0,
            categories: [],
            matches: [],
            warnings: []
        };
        
        var pageText = document.body ? document.body.innerText : '';
        var title = document.title || '';
        var allText = pageText + ' ' + title;
        
        for (var category in FraudPatterns) {
            var patterns = FraudPatterns[category];
            var categoryScore = 0;
            var categoryMatches = [];
            
            for (var i = 0; i < patterns.length; i++) {
                var p = patterns[i];
                var matches = allText.match(p.pattern);
                if (matches && matches.length > 0) {
                    categoryScore += p.weight * matches.length;
                    categoryMatches.push(p.desc);
                }
            }
            
            if (categoryScore > 0) {
                results.totalScore += categoryScore;
                results.categories.push(category);
                results.matches = results.matches.concat(categoryMatches);
            }
        }
        
        results.totalScore = Math.min(results.totalScore, 100);
        
        if (results.totalScore >= 60) {
            showWarning(results);
        }
        
        return results;
    }
    
    function showWarning(results) {
        var existing = document.getElementById('cb-fraud-warning');
        if (existing) return;
        
        var warning = document.createElement('div');
        warning.id = 'cb-fraud-warning';
        warning.style.cssText = 'position:fixed;top:0;left:0;right:0;z-index:2147483647;' +
            'background:linear-gradient(135deg,#ff6b6b,#ee5a24);color:white;' +
            'padding:12px 16px;font-size:14px;font-family:sans-serif;' +
            'box-shadow:0 2px 10px rgba(0,0,0,0.3);display:flex;' +
            'align-items:center;justify-content:space-between;';
        
        var message = document.createElement('div');
        message.innerHTML = '<strong>⚠️ 安全提醒</strong>: ' +
            '此页面可能包含诈骗或虚假信息，请谨慎操作！';
        
        var closeBtn = document.createElement('button');
        closeBtn.innerText = '关闭';
        closeBtn.style.cssText = 'background:rgba(255,255,255,0.2);border:none;' +
            'color:white;padding:6px 12px;border-radius:4px;cursor:pointer;margin-left:12px;';
        closeBtn.onclick = function() {
            warning.parentNode.removeChild(warning);
        };
        
        warning.appendChild(message);
        warning.appendChild(closeBtn);
        
        document.body.insertBefore(warning, document.body.firstChild);
        
        console.log('[ClearBrowser] Fraud detection result:', results);
    }
    
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', analyzePage);
    } else {
        setTimeout(analyzePage, 500);
    }
    
    console.log('[ClearBrowser] Fraud detection activated');
})();
        """.trimIndent()
    }
}
