# demo-dev-step：从数据库到前端新增一个 API 的完整步骤

以新增 **Category（资产分类）** 为例，走通"DB 表 → JPA 实体 → REST 接口 → 服务端实现 → 前端 client → JSF 页面"全链路。每一步都标注了对应的文件和真实项目（nttca-dcfms）里的同款写法。

改动前先构建一次确认基线可用：

```bash
export JAVA_HOME=E:\\workspace\\.toolchain\\jdk-21.0.11+10   # 本机 Maven 默认 JDK 20，必须切到 21
cd /e/workspace/dcfms-mini-demo
mvn clean package
```

---

## Step 1：demo-api —— 定义实体（对应 DB 表）

新建 `demo-api/src/main/java/com/example/dcfmsdemo/api/domain/Category.java`：

```java
package com.example.dcfmsdemo.api.domain;

import java.io.Serializable;
import jakarta.persistence.*;

@Entity
@Table(name = "category")          // 表名；启动时 Hibernate 自动建表（hbm2ddl.auto=update）
public class Category implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "UID")
    private Integer id;

    @Column(name = "PATH", length = 255)   // 真实项目的 category 是树形，用 path 表示层级
    private String path;

    @Column(name = "NAME", length = 100)
    private String name;

    @Column(name = "DESCRIPTION", length = 255)
    private String description;

    // getter/setter 省略，全部生成
}
```

要点：

- 实体放在 **api 模块**，前端 war 和服务端 war 共用同一个类（真实项目实体都在 `dcfms-api` 里）。
- 不需要手写建表 SQL：`demo-ws` 的 `applicationContext.xml` 里 `hbm2ddl.auto=update` 会按实体自动建/改表。
- 编译时 QueryDSL APT 会自动生成 `QCategory`（在 `demo-api/target/generated-sources`），**不要手写 Q 类**。
- 如果实体有 LAZY 关联要经 REST 返回，类上加 `@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})`（参考 `Asset.java`）。

## Step 2：demo-api —— 定义服务接口（REST 契约）

新建 `demo-api/src/main/java/com/example/dcfmsdemo/api/service/CategoryService.java`：

```java
package com.example.dcfmsdemo.api.service;

import java.util.List;
import com.example.dcfmsdemo.api.domain.Category;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

/**
 * 注意：类级【不要】写 @Path！
 * 基础路径由服务端 jaxrs:server 和客户端 jaxrs:client 的 address 分别提供；
 * 类级写了会被 CXF client 拼成 /categories/categories/ 导致 404。
 */
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public interface CategoryService {

    @GET
    @Path("/")
    List<Category> findAll();

    @GET
    @Path("/search/{keyword}/")
    List<Category> search(@PathParam("keyword") String keyword);

    @POST
    @Path("/save/")
    Category save(Category category);

    @POST
    @Path("/delete/{id}/")
    void delete(@PathParam("id") int id);
}
```

要点：JAX-RS 注解写在接口上，一份契约两端用——服务端实现它发布 REST，前端用 CXF 代理它发 HTTP。这就是真实项目 `AssetService.java` 的模式。

## Step 3：demo-ws —— Repository（持久层）

新建 `demo-ws/src/main/java/com/example/dcfmsdemo/ws/repository/CategoryRepository.java`：

```java
package com.example.dcfmsdemo.ws.repository;

import com.example.dcfmsdemo.api.domain.Category;
import com.example.dcfmsdemo.ws.repository.custom.CategoryRepositoryCustom;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Integer>, CategoryRepositoryCustom {
}
```

简单 CRUD 不需要任何实现类。需要复杂查询（多条件、分页）就走 **Custom + Impl + QueryDSL**（真实项目 `AssetRepositoryCustom`/`AssetRepositoryImpl` 的模式）：

`repository/custom/CategoryRepositoryCustom.java`：

```java
package com.example.dcfmsdemo.ws.repository.custom;

import java.util.List;
import com.example.dcfmsdemo.api.domain.Category;

public interface CategoryRepositoryCustom {
    List<Category> searchByKeyword(String keyword);
}
```

`repository/impl/CategoryRepositoryImpl.java`（类名必须是 接口名+Impl，Spring Data 才能织入）：

```java
package com.example.dcfmsdemo.ws.repository.impl;

import java.util.List;
import com.example.dcfmsdemo.api.domain.Category;
import com.example.dcfmsdemo.api.domain.QCategory;
import com.example.dcfmsdemo.ws.repository.custom.CategoryRepositoryCustom;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

public class CategoryRepositoryImpl implements CategoryRepositoryCustom {

    @PersistenceContext
    private EntityManager em;

    @Override
    public List<Category> searchByKeyword(final String keyword) {
        final QCategory c = QCategory.category;
        final String like = "%" + keyword + "%";
        return new JPAQueryFactory(em).selectFrom(c)
                .where(c.path.likeIgnoreCase(like)
                        .or(c.name.likeIgnoreCase(like)))
                .orderBy(c.id.asc())
                .fetch();
    }
}
```

Repository 不用注册任何 bean，`applicationContext.xml` 里的 `<jpa:repositories base-package="com.example.dcfmsdemo.ws.repository"/>` 会自动扫描。

## Step 4：demo-ws —— ServiceImpl（服务实现）

新建 `demo-ws/src/main/java/com/example/dcfmsdemo/ws/service/impl/CategoryServiceImpl.java`：

```java
package com.example.dcfmsdemo.ws.service.impl;

import java.util.List;
import com.example.dcfmsdemo.api.domain.Category;
import com.example.dcfmsdemo.api.service.CategoryService;
import com.example.dcfmsdemo.ws.repository.CategoryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional(readOnly = true)          // 事务边界在这一层
public class CategoryServiceImpl implements CategoryService {

    @Autowired
    private CategoryRepository categoryRepository;

    @Override
    public List<Category> findAll() {
        return categoryRepository.findAll();
    }

    @Override
    public List<Category> search(final String keyword) {
        return categoryRepository.searchByKeyword(keyword);
    }

    @Override
    @Transactional                          // 写方法覆盖只读
    public Category save(final Category category) {
        return categoryRepository.save(category);
    }

    @Override
    @Transactional
    public void delete(final int id) {
        categoryRepository.deleteById(id);
    }
}
```

要点：

- 实现类上**不需要**任何 JAX-RS 注解（注解都在接口上，CXF 会读接口的）。
- 如果返回的实体带 LAZY 关联，在事务内先触碰关联字段再返回（参考 `AssetServiceImpl.touchSite`），否则 Jackson 序列化会报懒加载异常。

## Step 5：demo-ws —— 注册 bean + 发布 REST

编辑 `demo-ws/src/main/resources/applicationContext.xml`，加两处：

```xml
<!-- 1) 实现类 bean（jacksonProvider 已存在，直接复用） -->
<bean id="categoryServiceImpl" class="com.example.dcfmsdemo.ws.service.impl.CategoryServiceImpl"/>

<!-- 2) 新服务单独一个 jaxrs:server，address 含完整子路径（照抄 sites/assets 的写法） -->
<jaxrs:server id="categoryRestServer" address="/rest/categories">
    <jaxrs:serviceBeans>
        <ref bean="categoryServiceImpl"/>
    </jaxrs:serviceBeans>
    <jaxrs:providers>
        <ref bean="jacksonProvider"/>
    </jaxrs:providers>
</jaxrs:server>
```

最终地址 = `http://localhost:8080/demo-ws/api` + `/rest/categories` + 接口方法上的 `@Path`。

可选：在 `DataInitializer` 里给 category 加几条示例数据（照抄 site/asset 的写法）。

## Step 6：demo-web —— 声明 CXF 客户端

编辑 `demo-web/src/main/resources/client-context.xml`，照抄现有两条，加一条：

```xml
<jaxrs:client id="categoryService"
              address="http://localhost:8080/demo-ws/api/rest/categories/"
              serviceClass="com.example.dcfmsdemo.api.service.CategoryService">
    <jaxrs:headers>
        <entry key="Accept" value="application/json"/>
    </jaxrs:headers>
    <jaxrs:providers>
        <ref bean="jacksonProvider"/>
    </jaxrs:providers>
</jaxrs:client>
```

注意：客户端 address 和服务端 `jaxrs:server` address 一一对应。根元素上的命名空间必须是 `http://cxf.apache.org/jaxrs-client`（已有的，别动）。

## Step 7：demo-web —— 页面调用

在 `AssetViewBean`（或新建一个 `CategoryViewBean`，`@Named @ViewScoped`）里加：

```java
private List<Category> categories;

private CategoryService categoryService() {
    return SpringBeanUtil.getBean("categoryService", CategoryService.class);
}

public void loadCategories() {
    categories = categoryService().findAll();   // 像调本地接口一样，实际走的是 HTTP/JSON
}

// getter ...
```

`index.xhtml` 里渲染，例如：

```xml
<p:dataTable value="#{assetViewBean.categories}" var="c">
    <p:column headerText="ID">#{c.id}</p:column>
    <p:column headerText="Path">#{c.path}</p:column>
    <p:column headerText="Name">#{c.name}</p:column>
</p:dataTable>
```

提醒：`p:panelGrid layout="grid"` 的 columns 必须是 12 的约数（1/2/3/4/6/12）。

## Step 8：构建、部署、验证

```bash
export JAVA_HOME=E:\\workspace\\.toolchain\\jdk-21.0.11+10
cd /e/workspace/dcfms-mini-demo
mvn clean package

# 部署：两个 war 都变了（api 是共享依赖），一起替换到 Tomcat webapps/
cp demo-ws/target/demo-ws.war demo-web/target/demo-web.war <tomcat>/webapps/
```

先用 curl 验证 ws 层（**分层排错的关键：先确认服务端通，再查前端**）：

```bash
# 新增
curl -X POST -H "Content-Type: application/json" \
  -d '{"path":"AC-ACE","name":"Air Conditioner","description":"demo"}' \
  http://localhost:8080/demo-ws/api/rest/categories/save/

# 查询
curl http://localhost:8080/demo-ws/api/rest/categories/
curl http://localhost:8080/demo-ws/api/rest/categories/search/air/

# 确认落库
mysql -uroot -p123456 dcfms_demo -e "SELECT * FROM category;"
```

ws 层通了但页面没数据 → 问题在前端（client-context.xml 地址、bean 名、xhtml）；ws 层不通 → 看 `catalina.out`/`localhost.log` 里 demo-ws 的启动异常。

## 常见坑（真实项目同款，详见 README 第 4 节）

1. `jaxrs:client` 命名空间是 `jaxrs-client` 不是 `jaxrs`。
2. 接口类级不要写 `@Path`，否则客户端路径拼重 404。
3. 每个服务一个 `jaxrs:server`，address 与客户端一一对应。
4. LAZY 关联要在事务内初始化后再返回。
5. 改了 demo-api 后**两个 war 都要重新部署**（契约是共享 jar）。
6. 本机构建必须 `export JAVA_HOME=E:\\workspace\\.toolchain\\jdk-21.0.11+10`（默认 JDK 20 编译不过）。

## 速查：新增一个 API 要碰的文件清单

| 层 | 文件 | 动作 |
|---|---|---|
| 实体 | `demo-api/.../domain/Xxx.java` | 新建 |
| 契约 | `demo-api/.../service/XxxService.java` | 新建（仅方法级 `@Path`） |
| 持久层 | `demo-ws/.../repository/XxxRepository.java`（+ custom/impl 可选） | 新建 |
| 实现 | `demo-ws/.../service/impl/XxxServiceImpl.java` | 新建 |
| 服务端装配 | `demo-ws/.../resources/applicationContext.xml` | 加 bean + `jaxrs:server` |
| 客户端装配 | `demo-web/.../resources/client-context.xml` | 加 `jaxrs:client` |
| 前端 | `demo-web` 的 Bean + xhtml | 调用 `SpringBeanUtil.getBean(...)` |
