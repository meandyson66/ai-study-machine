# 架构

单 Activity 原生 Kotlin/Compose 学习台配独立 HomeActivity。原生 Material 3 处理主题和布局。仅公式区域使用 WebView 加载 APK 内 KaTeX 0.16.22，文本经过 HTML 转义，网络加载关闭。

Scanner 使用 CameraX LifecycleCameraController，单线程读取亮度采样，比较帧差与边缘强度，稳定约 850 ms 后将一帧交给内置 ML Kit 中文识别器。完成回调释放 ImageProxy；收到候选区后退出扫描以停止重复提交。指纹阈值需要在不同摄像头上标定。导入图片按长边 2200 像素采样，支持旋转与四点透视映射。

MathTutor 的递归下降解析器在有界输入上执行有理数运算，以 BigInteger 约分。一次方程两边分别化为 ax+b，解出后代回。完全平方、部分单位换算和基础统计走限定语法。代码不执行用户输入。Workbook 将正确、需订正和无法确认分开记录。

Records 通过 SQLiteOpenHelper 使用参数化写入。导入文件有大小和记录数限制，整个导入使用事务。模型权重存放在应用私有目录，下载采用临时文件、定长限制、SHA-256 校验和原子替换。模型使用互斥锁，并在推理后释放。自建服务使用 OkHttp，Bearer 令牌由 Android Keystore 中的 AES-GCM 密钥保护。

当前采用直接 SQLite、SharedPreferences 与 Compose 状态管理。分层包含 UI、纯数学域、存储与推理接口。Room、Hilt、DataStore、完整 MVVM/StateFlow 分层尚未迁移。

dev.2 扩展了 SQLite v1 → v2 事务迁移，新增复习日期和逐日前台学习时长。导入兼容 study-v1 与 study-v2，重复导入按记录出现次数合并。实时相机路径使用八态枚举；低电量下保留手动抓拍，过热时暂停识别。在请求返回前，取消逻辑等待本机原生会话释放。

dev.3 导入照片后在后台生成长边 256 像素的采样图，依据边缘背景亮度寻找较亮的连通区域，用四个方向的顶点估计纸张四角。面积、凸性、填充比例及边界条件不满足时保留整图。学生可以拖动四角或旋转，再应用透视映射。相机清晰度检测单独对亮度平面的局部梯度采样，统计有显著变化的笔画边缘，使大片空白不会稀释边缘强度。
