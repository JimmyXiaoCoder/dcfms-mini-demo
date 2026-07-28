# dcfms-mini-demo

一个**最小可运行**的 Maven 多模块 demo，镜像真实项目 **DCFMS（数据中心设施管理系统，nttca-dcfms）** 的分层架构，用于理解完整调用链：

**JSF 前端 → CXF REST 客户端 → CXF REST 服务端 → Spring Data JPA / QueryDSL → MySQL**

## 1. 模块结构与真实项目对应关系

```
dcfms-mini-demo/
├── pom.xml            聚合 pom（packaging=pom）
├── demo-api/          jar：JPA 实体 + JAX-RS 注解的服务接口 + QueryDSL Q 类
├── demo-ws/           war：CXF REST 服务端 + Spring Data JPA + MySQL
└── demo-web/          war：JSF + PrimeFaces 前端 + CXF jaxrs:client
```

| demo 模块 | 真实项目模块 | 说明 |
|---|---|---|
| `demo-api` | `dcfms-api/asset-management-api` | 接口契约 + 实体单独成模块，前端 ws 两端共依赖 |
| `demo-ws`  | `dcfms-ws/asset-management-ws`  | CXF `jaxrs:server` 暴露 REST，Spring Data JPA 落库 |
| `demo-web` | `dcfms-portlet/*-portlet`       | 真实项目前端是 **Liferay portlet + JSF**，demo 用普通 war 简化，交互模式相同 |

## 2. 架构与一次请求的完整链路

```
┌──────────────────────────────────────────────────────────────────────────┐
│ Tomcat 10.1                                                              │
│                                                                          │
│  demo-web.war                          demo-ws.war                       │
│  ┌──────────────────────────┐   HTTP   ┌──────────────────────────────┐  │
│  │ index.xhtml (PrimeFaces) │  /JSON   │ CXFServlet  (/api/*)         │  │
│  │      ↓                   │ ───────► │      ↓                       │  │
│  │ AssetViewBean (@Named)   │          │ jaxrs:server (每服务一个地址) │  │
│  │      ↓                   │          │      ↓                       │  │
│  │ SpringBeanUtil.getBean   │          │ AssetServiceImpl (@Transact.)│  │
│  │      ↓                   │          │      ↓                       │  │
│  │ jaxrs:client (CXF 代理)  │          │ AssetRepository (Spring Data)│  │
│  └──────────────────────────┘          │      ↓                       │  │
│          共享 demo-api 契约            │ AssetRepositoryImpl(QueryDSL)│  │
│                                        │      ↓                       │  │
│                                        │ Hibernate → MySQL(dcfms_demo)│  │
│                                        └──────────────────────────────┘  │
└──────────────────────────────────────────────────────────────────────────┘
```

以"点击 Search"为例：

1. `index.xhtml` 中 `p:commandButton` 触发 `AssetViewBean.search()`；
2. `AssetViewBean` 是 JSF/CDI bean，不在 Spring 容器里，通过 `SpringBeanUtil.getBean("assetService", AssetService.class)` 拿到 Spring 容器中的 CXF 客户端代理（真实项目有完全相同的工具类）；
3. 该代理由 `client-context.xml` 中的 `<jaxrs:client>` 定义（真实项目里是 `META-INF/spring/web-service.xml`），把 Java 方法调用转成 HTTP 请求，用 Jackson 序列化/反序列化 JSON；
4. 请求到达 `demo-ws` 的 `CXFServlet`（`/api/*`），由 `applicationContext.xml` 中的 `<jaxrs:server>`（每个服务一个，address 分别为 `/rest/sites`、`/rest/assets`）路由到 `AssetServiceImpl`；
5. `AssetServiceImpl` 在 `@Transactional` 事务内调用 `AssetRepository`——其中模糊搜索由 `AssetRepositoryImpl` 用 QueryDSL（`JPAQueryFactory` + 自动生成的 `QAsset`）实现；
6. Hibernate 执行 SQL 查询 MySQL，结果沿原路返回，序列化为 JSON，前端刷新 `p:dataTable`。

## 3. 运行步骤

前置：JDK 21+、Maven 3.8+、MySQL 8、Tomcat 10.1.x。

```bash
# 1. MySQL 中建库（表由 hibernate.hbm2ddl.auto=update 自动创建，
#    示例数据由 DataInitializer 在首次启动时自动插入）
mysql -uroot -p -e "CREATE DATABASE dcfms_demo DEFAULT CHARSET utf8mb4;"

# 2. 按需修改数据库账号密码
#    demo-ws/src/main/resources/jdbc.properties （默认 root/root，localhost:3306）

# 3. 构建
mvn clean package

# 4. 部署：把 demo-ws/target/demo-ws.war 和 demo-web/target/demo-web.war
#    拷到 Tomcat 10.1 的 webapps/ 下，启动 Tomcat

# 5. 访问前端
#    http://localhost:8080/demo-web/index.xhtml
```

直接用 curl 验证 ws 层（绕过前端）：

```bash
# 站点列表
curl http://localhost:8080/demo-ws/api/rest/sites/

# 站点 1 下的资产
curl http://localhost:8080/demo-ws/api/rest/assets/by-site/1/

# QueryDSL 模糊搜索
curl http://localhost:8080/demo-ws/api/rest/assets/search/1/crac/

# 新增资产（POST JSON）
curl -X POST -H "Content-Type: application/json" \
  -d '{"localAssetId":"AC-ACE-IRAH-003","displayName":"CRAC Unit 003","category":"AC-ACE-IRAH","manufacturer":"ABB","productType":"crac-demo-003","serviceStatus":"IN_SERVICE","site":{"id":1}}' \
  http://localhost:8080/demo-ws/api/rest/assets/save/
```

## 4. 关键细节（搭建时实际踩过的坑，真实项目里也是同样的写法）

1. **`jaxrs:client` 的命名空间是 `http://cxf.apache.org/jaxrs-client`，不是 `http://cxf.apache.org/jaxrs`**
   （真实项目的 `web-service.xml` 也是这么写的）。写错会在 Spring 启动时报
   `cvc-complex-type: 无法找到元素 'jaxrs:client' 的声明`。
2. **服务接口的类级不写 `@Path`**：基础路径由服务端 `jaxrs:server` 的 address 和客户端
   `jaxrs:client` 的 address 各自提供。如果接口类级也写 `@Path("/sites/")`，CXF 客户端会把
   路径拼成 `/sites/sites/` 导致 404。真实项目 `asset-management-api` 的接口同样只有方法级 `@Path`。
3. **服务端每个服务一个 `<jaxrs:server>`**，address 含完整子路径（`/rest/sites`、`/rest/assets`），
   与客户端 address 一一对应——真实项目 `web-service.xml` 里每个 service 一条 client 配置就是这个模式。
4. **PrimeFaces 的 `p:panelGrid layout="grid"` 的 columns 必须是 12 的约数**（1/2/3/4/6/12），
   写 5 会直接 500。
5. **接口返回 JPA 实体时处理 LAZY**：`AssetServiceImpl` 在事务内先触碰 `site` 关联再返回，
   避免 Jackson 序列化时懒加载异常；实体上加 `@JsonIgnoreProperties({"hibernateLazyInitializer","handler"})`。

## 5. 与真实项目的差异清单
| 差异点 | 真实项目 | 本 demo |
|---|---|---|
| 前端形态 | Liferay portlet（OSGi/Liferay 容器） | 普通 war + FacesServlet |
| 权限/认证 | CAS 单点登录、Liferay 权限体系 | 无 |
| 审计 | Hibernate Envers | 无 |
| Q 类 | 生成后提交在 `src/generated` | `annotationProcessorPaths` 生成到 `target/generated-sources`，不提交 |
| 数据源 | 连接池（如 HikariCP/DBCP） | `DriverManagerDataSource`（最小化） |
| 日志 | log4j 等 | slf4j + logback |
| 数据库配置 | 环境-specific 配置 | `jdbc.properties` 统一写 localhost，自行修改 |
| 功能范围 | 数十个实体与服务 | Site / Asset 两个实体，仅演示增删查与 QueryDSL 搜索 |

## 6. 技术栈版本

Java 21（jakarta.* 命名空间）、Spring Framework 7.0.7、Spring Data JPA 4.0.5、Apache CXF 4.1.7、
Hibernate 7.2.12.Final、QueryDSL 5.1.0（jakarta classifier）、PrimeFaces 15.0.0（jakarta）、
Mojarra 4.1.4、Weld 6.0.3.Final、MySQL Connector/J 8.4.0、Jackson Jakarta RS provider 2.15.2、
Servlet API 6.0（provided）、slf4j 2.0.17 + logback 1.4.14，部署目标 Tomcat 10.1.x。
