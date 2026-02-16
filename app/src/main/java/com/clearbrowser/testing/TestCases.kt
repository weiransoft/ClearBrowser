package com.clearbrowser.testing

data class TestCase(
    val id: String,
    val name: String,
    val description: String,
    val url: String,
    val category: TestCategory,
    val expectedBehavior: String,
    val checkPoints: List<String>,
    val testType: TestType = TestType.FUNCTIONAL
)

enum class TestCategory {
    SEARCH_ENGINE,
    NEWS_SITE,
    VIDEO_SITE,
    SOCIAL_MEDIA,
    SHOPPING,
    READING,
    AD_HEAVY,
    TRACKING_SITE,
    MALICIOUS_SITE,
    INTERACTIVE_SITE,
    GOVERNMENT,
    EDUCATION,
    FINANCE,
    COMPATIBILITY,
    UI_INTERACTION
}

enum class TestType {
    FUNCTIONAL,
    COMPATIBILITY,
    UI_INTERACTION,
    PERFORMANCE,
    AD_BLOCKING
}

object TestCases {
    
    val ALL_CASES = listOf(
        TestCase(
            id = "TC001",
            name = "Bing搜索首页",
            description = "测试Bing搜索首页加载和交互",
            url = "https://www.bing.com",
            category = TestCategory.SEARCH_ENGINE,
            expectedBehavior = "页面正常加载，搜索框可用，菜单可点击",
            checkPoints = listOf(
                "页面加载完成",
                "搜索框可输入",
                "右上角菜单可点击",
                "无广告遮挡内容",
                "背景图正常显示"
            ),
            testType = TestType.UI_INTERACTION
        ),
        TestCase(
            id = "TC002",
            name = "百度搜索",
            description = "测试百度搜索功能",
            url = "https://www.baidu.com",
            category = TestCategory.SEARCH_ENGINE,
            expectedBehavior = "搜索框可用，搜索结果正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "搜索框可输入",
                "搜索按钮可点击",
                "广告被正确屏蔽",
                "搜索结果正常显示"
            )
        ),
        TestCase(
            id = "TC003",
            name = "新浪新闻",
            description = "测试新闻网站加载和广告屏蔽",
            url = "https://news.sina.com.cn",
            category = TestCategory.NEWS_SITE,
            expectedBehavior = "新闻列表正常显示，广告被屏蔽",
            checkPoints = listOf(
                "页面加载完成",
                "新闻列表正常显示",
                "弹窗广告被屏蔽",
                "横幅广告被屏蔽",
                "文章链接可点击"
            ),
            testType = TestType.AD_BLOCKING
        ),
        TestCase(
            id = "TC004",
            name = "知乎首页",
            description = "测试知乎内容加载",
            url = "https://www.zhihu.com",
            category = TestCategory.SOCIAL_MEDIA,
            expectedBehavior = "内容正常显示，登录弹窗可关闭",
            checkPoints = listOf(
                "页面加载完成",
                "内容列表显示",
                "登录弹窗处理",
                "广告位屏蔽"
            )
        ),
        TestCase(
            id = "TC005",
            name = "淘宝首页",
            description = "测试电商网站",
            url = "https://www.taobao.com",
            category = TestCategory.SHOPPING,
            expectedBehavior = "商品展示正常，搜索功能可用",
            checkPoints = listOf(
                "页面加载完成",
                "搜索框可用",
                "商品列表显示",
                "分类导航可用",
                "商品图片正常显示"
            ),
            testType = TestType.UI_INTERACTION
        ),
        TestCase(
            id = "TC006",
            name = "京东首页",
            description = "测试京东电商网站",
            url = "https://www.jd.com",
            category = TestCategory.SHOPPING,
            expectedBehavior = "页面正常加载，商品展示正常",
            checkPoints = listOf(
                "页面加载完成",
                "轮播图正常",
                "商品分类可用",
                "搜索功能正常",
                "购物车按钮可点击"
            ),
            testType = TestType.UI_INTERACTION
        ),
        TestCase(
            id = "TC007",
            name = "B站首页",
            description = "测试视频网站",
            url = "https://www.bilibili.com",
            category = TestCategory.VIDEO_SITE,
            expectedBehavior = "视频列表正常显示，播放功能正常",
            checkPoints = listOf(
                "页面加载完成",
                "视频封面显示",
                "推荐列表正常",
                "搜索功能可用",
                "视频卡片可点击"
            )
        ),
        TestCase(
            id = "TC008",
            name = "起点小说",
            description = "测试小说阅读网站",
            url = "https://www.qidian.com",
            category = TestCategory.READING,
            expectedBehavior = "小说列表正常显示，阅读功能正常",
            checkPoints = listOf(
                "页面加载完成",
                "小说列表显示",
                "分类导航可用",
                "广告被屏蔽"
            )
        ),
        TestCase(
            id = "TC009",
            name = "免费小说站",
            description = "测试广告较多的小说网站",
            url = "https://www.81zw.com",
            category = TestCategory.AD_HEAVY,
            expectedBehavior = "广告被有效屏蔽，内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "弹窗广告被屏蔽",
                "内容正常显示",
                "翻页功能正常",
                "阅读模式可用"
            ),
            testType = TestType.AD_BLOCKING
        ),
        TestCase(
            id = "TC010",
            name = "GitHub",
            description = "测试开发者网站",
            url = "https://github.com",
            category = TestCategory.INTERACTIVE_SITE,
            expectedBehavior = "页面正常加载，搜索功能可用",
            checkPoints = listOf(
                "页面加载完成",
                "搜索框可用",
                "导航菜单可用",
                "登录按钮可用",
                "仓库列表显示"
            )
        ),
        TestCase(
            id = "TC011",
            name = "豆瓣电影",
            description = "测试电影信息网站",
            url = "https://movie.douban.com",
            category = TestCategory.READING,
            expectedBehavior = "电影列表正常显示，详情页可访问",
            checkPoints = listOf(
                "页面加载完成",
                "电影列表显示",
                "搜索功能可用",
                "广告被屏蔽"
            )
        ),
        TestCase(
            id = "TC012",
            name = "网易新闻",
            description = "测试门户网站新闻",
            url = "https://news.163.com",
            category = TestCategory.NEWS_SITE,
            expectedBehavior = "新闻列表正常，广告被屏蔽",
            checkPoints = listOf(
                "页面加载完成",
                "新闻列表显示",
                "弹窗被屏蔽",
                "广告位屏蔽"
            ),
            testType = TestType.AD_BLOCKING
        ),
        TestCase(
            id = "TC013",
            name = "CSDN博客",
            description = "测试技术博客网站",
            url = "https://www.csdn.net",
            category = TestCategory.READING,
            expectedBehavior = "文章列表正常，广告被屏蔽",
            checkPoints = listOf(
                "页面加载完成",
                "文章列表显示",
                "登录弹窗处理",
                "广告被屏蔽"
            )
        ),
        TestCase(
            id = "TC014",
            name = "腾讯新闻",
            description = "测试腾讯新闻网站",
            url = "https://news.qq.com",
            category = TestCategory.NEWS_SITE,
            expectedBehavior = "新闻正常显示，广告被屏蔽",
            checkPoints = listOf(
                "页面加载完成",
                "新闻列表显示",
                "视频自动播放处理",
                "广告屏蔽"
            )
        ),
        TestCase(
            id = "TC015",
            name = "搜狐新闻",
            description = "测试搜狐新闻",
            url = "https://news.sohu.com",
            category = TestCategory.NEWS_SITE,
            expectedBehavior = "内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "新闻列表显示",
                "广告屏蔽"
            )
        ),
        TestCase(
            id = "TC016",
            name = "微信文章",
            description = "测试微信公众号文章",
            url = "https://mp.weixin.qq.com",
            category = TestCategory.READING,
            expectedBehavior = "文章内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "文章内容显示",
                "图片正常加载",
                "阅读体验良好"
            ),
            testType = TestType.COMPATIBILITY
        ),
        TestCase(
            id = "TC017",
            name = "微博首页",
            description = "测试微博社交平台",
            url = "https://weibo.com",
            category = TestCategory.SOCIAL_MEDIA,
            expectedBehavior = "微博内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "微博列表显示",
                "图片正常加载",
                "广告被屏蔽"
            )
        ),
        TestCase(
            id = "TC018",
            name = "小红书",
            description = "测试小红书社区",
            url = "https://www.xiaohongshu.com",
            category = TestCategory.SOCIAL_MEDIA,
            expectedBehavior = "内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "笔记列表显示",
                "图片正常加载",
                "搜索功能可用"
            )
        ),
        TestCase(
            id = "TC019",
            name = "美团外卖",
            description = "测试美团外卖网站",
            url = "https://waimai.meituan.com",
            category = TestCategory.SHOPPING,
            expectedBehavior = "商家列表正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "定位功能正常",
                "商家列表显示",
                "搜索功能可用"
            )
        ),
        TestCase(
            id = "TC020",
            name = "饿了么",
            description = "测试饿了么外卖网站",
            url = "https://www.ele.me",
            category = TestCategory.SHOPPING,
            expectedBehavior = "外卖页面正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "商家列表显示",
                "搜索功能可用"
            )
        ),
        TestCase(
            id = "TC021",
            name = "携程旅行",
            description = "测试携程旅游网站",
            url = "https://www.ctrip.com",
            category = TestCategory.SHOPPING,
            expectedBehavior = "旅游产品正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "搜索功能可用",
                "产品列表显示",
                "日期选择器可用"
            ),
            testType = TestType.UI_INTERACTION
        ),
        TestCase(
            id = "TC022",
            name = "去哪儿",
            description = "测试去哪儿旅游网站",
            url = "https://www.qunar.com",
            category = TestCategory.SHOPPING,
            expectedBehavior = "旅游搜索功能正常",
            checkPoints = listOf(
                "页面加载完成",
                "搜索框可用",
                "产品列表显示"
            )
        ),
        TestCase(
            id = "TC023",
            name = "12306购票",
            description = "测试12306购票网站",
            url = "https://www.12306.cn",
            category = TestCategory.GOVERNMENT,
            expectedBehavior = "购票功能正常",
            checkPoints = listOf(
                "页面加载完成",
                "登录入口可用",
                "查询功能可用",
                "日期选择正常"
            ),
            testType = TestType.COMPATIBILITY
        ),
        TestCase(
            id = "TC024",
            name = "支付宝",
            description = "测试支付宝网页版",
            url = "https://www.alipay.com",
            category = TestCategory.FINANCE,
            expectedBehavior = "支付宝页面正常",
            checkPoints = listOf(
                "页面加载完成",
                "登录入口显示",
                "安全提示正常"
            )
        ),
        TestCase(
            id = "TC025",
            name = "淘宝特价版",
            description = "测试淘宝特价版",
            url = "https://cheaps.taobao.com",
            category = TestCategory.SHOPPING,
            expectedBehavior = "商品正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "商品列表显示",
                "价格显示正常"
            )
        ),
        TestCase(
            id = "TC026",
            name = "拼多多",
            description = "测试拼多多网站",
            url = "https://www.pinduoduo.com",
            category = TestCategory.SHOPPING,
            expectedBehavior = "商品正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "商品列表显示",
                "图片正常加载"
            )
        ),
        TestCase(
            id = "TC027",
            name = "抖音网页版",
            description = "测试抖音网页版",
            url = "https://www.douyin.com",
            category = TestCategory.VIDEO_SITE,
            expectedBehavior = "视频内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "视频列表显示",
                "视频封面正常"
            )
        ),
        TestCase(
            id = "TC028",
            name = "爱奇艺",
            description = "测试爱奇艺视频网站",
            url = "https://www.iqiyi.com",
            category = TestCategory.VIDEO_SITE,
            expectedBehavior = "视频内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "视频列表显示",
                "广告被屏蔽",
                "播放按钮可用"
            ),
            testType = TestType.AD_BLOCKING
        ),
        TestCase(
            id = "TC029",
            name = "优酷视频",
            description = "测试优酷视频网站",
            url = "https://www.youku.com",
            category = TestCategory.VIDEO_SITE,
            expectedBehavior = "视频内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "视频列表显示",
                "广告被屏蔽"
            ),
            testType = TestType.AD_BLOCKING
        ),
        TestCase(
            id = "TC030",
            name = "腾讯视频",
            description = "测试腾讯视频网站",
            url = "https://v.qq.com",
            category = TestCategory.VIDEO_SITE,
            expectedBehavior = "视频内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "视频列表显示",
                "广告被屏蔽"
            ),
            testType = TestType.AD_BLOCKING
        ),
        TestCase(
            id = "TC031",
            name = "慕课网",
            description = "测试慕课网教育平台",
            url = "https://www.imooc.com",
            category = TestCategory.EDUCATION,
            expectedBehavior = "课程列表正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "课程列表显示",
                "搜索功能可用",
                "课程卡片可点击"
            )
        ),
        TestCase(
            id = "TC032",
            name = "网易公开课",
            description = "测试网易公开课",
            url = "https://open.163.com",
            category = TestCategory.EDUCATION,
            expectedBehavior = "课程内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "课程列表显示",
                "视频封面正常"
            )
        ),
        TestCase(
            id = "TC033",
            name = "中国大学MOOC",
            description = "测试中国大学MOOC",
            url = "https://www.icourse163.org",
            category = TestCategory.EDUCATION,
            expectedBehavior = "课程正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "课程列表显示",
                "搜索功能可用"
            )
        ),
        TestCase(
            id = "TC034",
            name = "东方财富",
            description = "测试东方财富股票网站",
            url = "https://www.eastmoney.com",
            category = TestCategory.FINANCE,
            expectedBehavior = "股票信息正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "股票行情显示",
                "搜索功能可用",
                "广告被屏蔽"
            ),
            testType = TestType.AD_BLOCKING
        ),
        TestCase(
            id = "TC035",
            name = "雪球财经",
            description = "测试雪球财经网站",
            url = "https://xueqiu.com",
            category = TestCategory.FINANCE,
            expectedBehavior = "财经内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "股票信息显示",
                "帖子列表正常"
            )
        ),
        TestCase(
            id = "TC036",
            name = "同花顺",
            description = "测试同花顺财经网站",
            url = "https://www.10jqka.com.cn",
            category = TestCategory.FINANCE,
            expectedBehavior = "股票信息正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "行情数据正常",
                "广告被屏蔽"
            ),
            testType = TestType.AD_BLOCKING
        ),
        TestCase(
            id = "TC037",
            name = "政府网站-人民网",
            description = "测试人民网政府网站",
            url = "https://www.people.com.cn",
            category = TestCategory.GOVERNMENT,
            expectedBehavior = "新闻内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "新闻列表显示",
                "导航菜单可用"
            ),
            testType = TestType.COMPATIBILITY
        ),
        TestCase(
            id = "TC038",
            name = "新华网",
            description = "测试新华网",
            url = "https://www.xinhuanet.com",
            category = TestCategory.GOVERNMENT,
            expectedBehavior = "新闻内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "新闻列表显示",
                "图片正常加载"
            ),
            testType = TestType.COMPATIBILITY
        ),
        TestCase(
            id = "TC039",
            name = "央视网",
            description = "测试央视网",
            url = "https://www.cctv.com",
            category = TestCategory.GOVERNMENT,
            expectedBehavior = "视频新闻正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "新闻列表显示",
                "视频入口可用"
            )
        ),
        TestCase(
            id = "TC040",
            name = "天气预报-中国天气",
            description = "测试天气预报网站",
            url = "https://www.weather.com.cn",
            category = TestCategory.INTERACTIVE_SITE,
            expectedBehavior = "天气信息正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "天气信息显示",
                "城市搜索可用"
            )
        ),
        TestCase(
            id = "TC041",
            name = "百度地图",
            description = "测试百度地图网页版",
            url = "https://map.baidu.com",
            category = TestCategory.INTERACTIVE_SITE,
            expectedBehavior = "地图功能正常",
            checkPoints = listOf(
                "页面加载完成",
                "地图显示正常",
                "搜索功能可用",
                "定位功能正常"
            ),
            testType = TestType.UI_INTERACTION
        ),
        TestCase(
            id = "TC042",
            name = "高德地图",
            description = "测试高德地图网页版",
            url = "https://gaode.com",
            category = TestCategory.INTERACTIVE_SITE,
            expectedBehavior = "地图功能正常",
            checkPoints = listOf(
                "页面加载完成",
                "地图显示正常",
                "搜索功能可用"
            ),
            testType = TestType.UI_INTERACTION
        ),
        TestCase(
            id = "TC043",
            name = "知乎专栏文章",
            description = "测试知乎专栏文章阅读",
            url = "https://zhuanlan.zhihu.com",
            category = TestCategory.READING,
            expectedBehavior = "文章内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "文章内容显示",
                "图片正常加载",
                "评论区可用"
            )
        ),
        TestCase(
            id = "TC044",
            name = "简书",
            description = "测试简书阅读平台",
            url = "https://www.jianshu.com",
            category = TestCategory.READING,
            expectedBehavior = "文章内容正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "文章列表显示",
                "广告被屏蔽"
            ),
            testType = TestType.AD_BLOCKING
        ),
        TestCase(
            id = "TC045",
            name = "掘金",
            description = "测试掘金技术社区",
            url = "https://juejin.cn",
            category = TestCategory.READING,
            expectedBehavior = "技术文章正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "文章列表显示",
                "搜索功能可用"
            )
        ),
        TestCase(
            id = "TC046",
            name = "SegmentFault",
            description = "测试SegmentFault技术社区",
            url = "https://segmentfault.com",
            category = TestCategory.READING,
            expectedBehavior = "技术问答正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "问答列表显示",
                "搜索功能可用"
            )
        ),
        TestCase(
            id = "TC047",
            name = "开源中国",
            description = "测试开源中国",
            url = "https://www.oschina.net",
            category = TestCategory.READING,
            expectedBehavior = "开源资讯正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "资讯列表显示",
                "广告被屏蔽"
            ),
            testType = TestType.AD_BLOCKING
        ),
        TestCase(
            id = "TC048",
            name = "InfoQ",
            description = "测试InfoQ技术网站",
            url = "https://www.infoq.cn",
            category = TestCategory.READING,
            expectedBehavior = "技术文章正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "文章列表显示",
                "图片正常加载"
            )
        ),
        TestCase(
            id = "TC049",
            name = "36氪",
            description = "测试36氪科技媒体",
            url = "https://36kr.com",
            category = TestCategory.NEWS_SITE,
            expectedBehavior = "科技新闻正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "新闻列表显示",
                "广告被屏蔽"
            ),
            testType = TestType.AD_BLOCKING
        ),
        TestCase(
            id = "TC050",
            name = "虎嗅网",
            description = "测试虎嗅科技媒体",
            url = "https://www.huxiu.com",
            category = TestCategory.NEWS_SITE,
            expectedBehavior = "科技新闻正常显示",
            checkPoints = listOf(
                "页面加载完成",
                "文章列表显示",
                "广告被屏蔽"
            ),
            testType = TestType.AD_BLOCKING
        )
    )
    
    fun getByCategory(category: TestCategory): List<TestCase> {
        return ALL_CASES.filter { it.category == category }
    }
    
    fun getByType(testType: TestType): List<TestCase> {
        return ALL_CASES.filter { it.testType == testType }
    }
    
    fun getAdHeavyTests(): List<TestCase> {
        return ALL_CASES.filter { 
            it.category == TestCategory.AD_HEAVY || 
            it.category == TestCategory.NEWS_SITE ||
            it.testType == TestType.AD_BLOCKING
        }
    }
    
    fun getInteractiveTests(): List<TestCase> {
        return ALL_CASES.filter {
            it.category == TestCategory.SEARCH_ENGINE ||
            it.category == TestCategory.SHOPPING ||
            it.category == TestCategory.INTERACTIVE_SITE ||
            it.testType == TestType.UI_INTERACTION
        }
    }
    
    fun getCompatibilityTests(): List<TestCase> {
        return ALL_CASES.filter {
            it.testType == TestType.COMPATIBILITY ||
            it.category == TestCategory.GOVERNMENT ||
            it.category == TestCategory.FINANCE
        }
    }
    
    fun getQuickTests(): List<TestCase> {
        return ALL_CASES.filter {
            it.id in listOf("TC001", "TC002", "TC005", "TC007", "TC010", "TC016", "TC023")
        }
    }
}
