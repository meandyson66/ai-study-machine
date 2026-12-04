# 模型接口与路由

TeacherProvider 接收有序角色消息，返回完整文字并可回调增量。LocalProvider 加载 MediaPipe .task，按设备 ABI、温度、可用内存与权重大小初筛，最终由运行时实际加载判定。手动导入要求填写发布者校验值。自建服务使用标准 chat/completions 接口，支持 SSE 分块、取消和超时；请求不跟随重定向。默认离线，无法解析的数学问题由学生决定是否带入 AI 对话。

候选 Qwen2.5-0.5B-Instruct 动态 INT8 的文件大小为 546660344 字节。仓库提交为 49bfd323c25c9dae2118906e1f3ffd16e0729b13，SHA-256 为 e608953f169aeb1bd7b9155fec2559825e08453fc209b84eda3a781ed0452fd2。模型卡标注 Apache 2.0，分发时须履行许可证和通知义务。APK 不附带该权重。发布者给出的设备性能不能替代本工程的真机测试。[模型卡](https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct)

本机路径采用可直接调用 Kotlin/Java API 的 MediaPipe 运行时，以减少 JNI 自维护成本。llama.cpp 适合 GGUF，ONNX Runtime 与 ExecuTorch 需要与对应导出格式和算子匹配。本版本不把这些格式当作 .task 导入。MediaPipe LLM Inference 已处于维护阶段，后续运行时迁移需重新验证权重格式。

FreeApiProvider 限定 OpenRouter 官方主机及 :free 模型，传入零价格过滤并禁用提供方回退。PaidApiProvider 限定高精度模式，逐次要求家长 PIN 和发送授权，在题目离开设备前访问 /key 检查非管理密钥、非周期重置、服务端累计上限、剩余额度以及 BYOK 纳入限额。字段缺失、余额为零、服务端上限超过家长预算或预检失败均停止。没有自动充值流程。第三方实际扣费边界依赖服务商执行限额。测试中未发送任何付费请求。

接口协议依据 [密钥查询](https://openrouter.ai/docs/api/api-reference/api-keys/get-current-key)、[免费模型](https://openrouter.ai/docs/guides/routing/model-variants/free) 和 [价格过滤与路由](https://openrouter.ai/docs/guides/routing/provider-selection)。

对话接受文字。相册与摄像头先在本机 OCR，当前适配器未声明视觉理解能力。生成讲解采用固定中文字段，格式匹配时保留结构化结果，解析失败保留原文。AI 推断与数学引擎的代入校验分别展示。 