# demo-debug：JSF + CXF 架构下的接口定位与 Debug 思路

## 0. 先理解：为什么 F12 看不到"接口"

SpringBoot + Vue 项目中，浏览器直接调 REST，F12 → Network 就能看到 URL。而本架构（也是真实项目 nttca-dcfms 的架构）有**两次 HTTP，第二次对浏览器不可见**：

```
浏览器 ──① JSF postback (partial/ajax)──► demo-web (JSF 服务端渲染)
                                            │
                                            └──② CXF client (HTTP/JSON)──► demo-ws (REST)
```

- ① 浏览器只看到对 `index.xhtml` 自己的 AJAX postback（`jakarta.faces.partial.ajax=true`），**所有按钮都打到同一个 URL**，没有业务接口名。
- ② 真正的业务 REST 调用（demo-web → demo-ws）发生在**服务器之间**，浏览器永远看不到。

所以排查思路要从"看 Network"切换为"**按链路顺藤摸瓜 + 分层隔离**"。

## 1. 链路地图：四层对应关系（定位的基础）

任何一次页面操作，都能沿这条链找到代码：

```
xhtml 组件 (id) → bean 方法 → client-context.xml (jaxrs:client) → REST URL
                                                              → applicationContext.xml (jaxrs:server)
                                                              → ServiceImpl → Repository → SQL
```

以"点 Search 按钮"为例走一遍：

1. **xhtml 组件**：`index.xhtml` 里 Search 按钮 `actionListener="#{assetViewBean.search}"`
2. **bean 方法**：`AssetViewBean.search()` → `assetService().search(siteId, keyword)`
3. **client 声明**：`SpringBeanUtil.getBean("assetService", ...)` → `client-context.xml` 里 `id="assetService"` 的 `jaxrs:client`，address = `http://localhost:8080/demo-ws/api/rest/assets/`
4. **REST URL**：address + 接口方法 `@Path` = `GET /demo-ws/api/rest/assets/search/{siteId}/{keyword}/`（接口在 demo-api 的 `AssetService.java`）
5. **服务端**：demo-ws `applicationContext.xml` 里 `address="/rest/assets"` 的 `jaxrs:server` → `AssetServiceImpl.search()`
6. **SQL**：`AssetRepositoryImpl.searchBySiteAndKeyword()`（QueryDSL）→ Hibernate 生成 SQL

## 2. F12 依然有用：从 postback 拿到组件 id

JSF 的 AJAX 请求虽然 URL 都一样，但**表单参数里有线索**：

- `jakarta.faces.source=mainForm:j_idt7` → 触发组件的 client id
- `jakarta.faces.partial.execute` / `render` → 哪些组件参与本次请求/刷新
- 响应是 partial XML，`<update id="...">` 里是刷新的 HTML 片段

拿到组件 id（如 `mainForm:site`）→ 到 xhtml 里搜 `id="site"` → 看它的 `p:ajax listener` 或按钮的 `actionListener` → 定位到 bean 方法。**这是从页面现象反推代码的入口。**

## 3. 核心方法：分层隔离，curl 复现

既然浏览器看不到第②次调用，就**绕过前端直接打 ws**，把问题切成两半：

```bash
# 页面搜索没数据？直接 curl 同样的接口：
curl http://localhost:8080/demo-ws/api/rest/assets/search/1/crac/
```

- **curl 正常，页面异常** → 问题在前端层：查 `client-context.xml` 地址、bean 逻辑、xhtml 的 update 目标 id、JSF 异常（看 demo-web 的日志）。
- **curl 也异常** → 问题在服务端层：查 demo-ws 启动日志、ServiceImpl、Repository、数据库。
- **curl 返回 404** → 路径拼错：检查接口类级是否误加了 `@Path`（会拼成 `/assets/assets/`）、jaxrs:server 与 jaxrs:client 的 address 是否对应。
- **curl 返回 500** → 看 demo-ws 日志里的堆栈（详见第 4 节日志位置）。

真实项目同理：跳过 Liferay 页面，直接 curl `asset-management-ws` 的 REST 端点，先把"是 portlet 的问题还是 ws 的问题"切开。

## 4. 日志：让两次 HTTP 和 SQL 都现形

### 4.1 Tomcat 日志位置（先看这里）

```
<tomcat>/logs/catalina.yyyy-MM-dd.log     # 启动、部署、Spring/CXF 初始化异常
<tomcat>/logs/localhost.yyyy-MM-dd.log    # 应用内未捕获异常的完整堆栈（最重要）
<tomcat>/logs/localhost_access_log.*.txt  # 每个 HTTP 请求（能确认 ws 有没有被调到）
```

启动失败看 catalina + localhost；运行期 500 看 localhost.log 的"根本原因"（最后一层 Caused by 才是真相）。

### 4.2 CXF 请求/响应日志（demo 已内置）

demo-ws 的 `applicationContext.xml` 和 demo-web 的 `client-context.xml` 已经配好了 `LoggingFeature`（prettyLogging=true），每次 REST 调用的 Address、HttpMethod、Headers、JSON Body 都会以 INFO 级别打到控制台/日志，形如：

```
INFO org.apache.cxf.services.AssetServiceImpl.REQ_IN -- REQ_IN
    Address: http://localhost:8081/demo-ws/api/rest/assets/by-site/1/
    HttpMethod: GET
```

这相当于把浏览器看不到的第②次调用"捞"出来——服务端（demo-ws）和客户端（demo-web）两侧都会打。（真实项目已有类似机制：`AssetWSLoggingInInterceptor`。）配置方法如下，如想去掉把 `jaxrs:features` 段删掉即可：

```xml
<bean id="loggingFeature" class="org.apache.cxf.ext.logging.LoggingFeature">
    <property name="prettyLogging" value="true"/>
</bean>

<jaxrs:server id="assetRestServer" address="/rest/assets">
    <jaxrs:serviceBeans><ref bean="assetServiceImpl"/></jaxrs:serviceBeans>
    <jaxrs:providers><ref bean="jacksonProvider"/></jaxrs:providers>
    <jaxrs:features><ref bean="loggingFeature"/></jaxrs:features>
</jaxrs:server>
```

### 4.3 打印 SQL

`applicationContext.xml` 的 jpaProperties 里把 `hibernate.show_sql` 改成 `true`；更精细的做法是加 `logback.xml`：

```xml
<logger name="org.hibernate.SQL" level="DEBUG"/>
<logger name="org.hibernate.orm.deprecation" level="ERROR"/>
```

### 4.4 JSF 阶段

JSF 请求处理分 6 个阶段，校验失败会静默跳过 action——页面"点了没反应"多半是校验/转换失败。把 `p:messages` 放到表单里并确保按钮的 `update` 包含它，错误信息才会显示。

## 5. 远程 Debug：两个 JVM，两套断点

demo-web 和 demo-ws 是两个独立应用（甚至在两个 Tomcat），要分别 attach：

1. 启动 Tomcat 时加 JDWP 参数（写进 `bin/setenv.sh` 或启动命令前 export）：

```bash
export JAVA_OPTS="-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=5005"
```

2. IDEA → Run → Edit Configurations → `+` → **Remote JVM Debug**，Host `localhost`、Port `5005`，源码选 demo 工程。
3. 断点位置按层选：
   - 怀疑前端：断 `AssetViewBean.search()`、`SpringBeanUtil.getBean()`（attach demo-web 所在 JVM）
   - 怀疑服务端：断 `AssetServiceImpl.search()`、`AssetRepositoryImpl`（attach demo-ws 所在 JVM）
4. 两个 Tomcat 就要两个 JDWP 端口（如 5005/5006）、两个 Remote Debug 配置。suspend=n 表示不挂起等待；排查启动期问题改成 suspend=y，等 IDE 连上才继续。

真实项目同样适用：Liferay 和 ws 各自是独立 JVM，分别开 JDWP 端口 attach。

## 6. 进阶：抓服务器之间的包（一般不需要）

极少数情况（怀疑序列化/Header 问题）想看②的原始报文，不必上抓包工具，优先用 4.2 的 CXF LoggingFeature；真要抓，可用 Fiddler/mitmproxy 做代理，把 client-context.xml 的 address 指向代理端口即可。

## 7. 常见问题 → 定位速查表

| 现象 | 大概率原因 | 去哪查 |
|---|---|---|
| 页面点了没反应，无报错 | JSF 校验失败吞掉了 action | 表单里的 p:messages；按钮 update 是否含 messages |
| 页面 500，WELD-000049 Unable to invoke init() | bean 的 @PostConstruct 里调 ws 失败 | localhost.log 最后一层 Caused by（如 404/连接拒绝） |
| curl 404 | 路径拼重（接口类级 @Path）或 address 不对应 | client-context.xml vs applicationContext.xml 的 address |
| curl 500，LazyInitializationException | LAZY 关联在事务外被 Jackson 序列化 | ServiceImpl 里事务内 touch 关联；实体加 @JsonIgnoreProperties |
| 启动失败，cvc-complex-type 校验错 | XML 命名空间/子元素顺序错（如 jaxrs vs jaxrs-client、providers/headers 顺序） | catalina.log 的 SAXParseException 行号 |
| 列表永远空 | 连错库 / siteId 对不上 / DataInitializer 没跑 | mysql 直接查表；hibernate.show_sql |
| 改了接口两边行为不一致 | 只重新部署了一个 war（demo-api 是共享契约） | 两个 war 一起重新部署 |
| ViewExpiredException | JSF View 过期（session 超时/集群） | 刷新页面重试；真实项目里调 Liferay session 配置 |

## 8. 迁移到真实项目（nttca-dcfms）时的注意点

- 前端是 **Liferay portlet**，日志在 Liferay 的 `logs/` 下；JSF postback URL 带 portlet namespace（`p_p_id` 等参数），但"组件 id → xhtml → bean"的定位方法完全一样。
- client 声明在各 portlet 的 `META-INF/spring/web-service.xml`，地址属性 `${asset-management-ws.adress}` 指向真实 ws 部署地址。
- 真实接口在 `dcfms-api/*-api` 模块，同样只有方法级 `@Path`；"接口文件 + client address"即可推出完整 URL。
- 权限问题伪装成数据问题：列表为空先想 `PermissionUtil` 按 site 过滤，不一定是 SQL 错了。
