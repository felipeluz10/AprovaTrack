package br.com.aprovatrack;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@Testcontainers
@SpringBootTest(properties = "app.security.bootstrap-token=test-only-bootstrap-secret")
@AutoConfigureMockMvc
class AprovaTrackApplicationTests {
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18")
            .withDatabaseName("aprovatrack_test").withUsername("aprovatrack").withPassword("aprovatrack_test");
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired MockMvc mvc;

    @DynamicPropertySource
    static void configureDataSource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test void contextLoadsAndConnectsToPostgreSql18() {
        assertThat(jdbcTemplate.queryForObject("SHOW server_version", String.class)).startsWith("18.");
        assertThat(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).isEqualTo(1);
    }

    @Test void exposesPublicHealthEndpoint() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    @Test void appliesInitialFlywayMigrations() {
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='app' AND table_name='user_account'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='app' AND table_name='category_discipline'",
                Integer.class)).isEqualTo(1);
    }

    @Test void bootstrapsAuthenticatesAndManagesLibraryForTheAuthenticatedOwner() throws Exception {
        mvc.perform(get("/api/auth/bootstrap/status")).andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));
        String bootstrap = """
                {"token":"test-only-bootstrap-secret","email":"Study.User@example.com",
                 "displayName":"Study User","password":"a-long-test-password-2026"}
                """;
        MvcResult csrfResult = mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk()).andReturn();
        String csrfJson = csrfResult.getResponse().getContentAsString();
        String csrfToken = csrfJson.substring(csrfJson.indexOf("\"token\":\"") + 9,
                csrfJson.indexOf("\"", csrfJson.indexOf("\"token\":\"") + 9));
        var anonymousSession = (org.springframework.mock.web.MockHttpSession) csrfResult.getRequest().getSession(false);
        assertThat(anonymousSession).isNotNull();

        mvc.perform(post("/api/auth/bootstrap").session(anonymousSession)
                .header("X-CSRF-TOKEN", csrfToken)
                .contentType(MediaType.APPLICATION_JSON).content(bootstrap))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/auth/bootstrap/status")).andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
        String hash = jdbcTemplate.queryForObject("SELECT password_hash FROM app.user_account", String.class);
        assertThat(hash).startsWith("{bcrypt}").doesNotContain("a-long-test-password-2026");
        mvc.perform(post("/api/auth/bootstrap").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(bootstrap))
                .andExpect(status().isConflict());

        String login = """
                {"email":"STUDY.USER@example.com","password":"a-long-test-password-2026"}
                """;
        mvc.perform(post("/api/auth/login").session(anonymousSession)
                .header("X-CSRF-TOKEN", csrfToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"STUDY.USER@example.com","password":"incorrect-password"}
                        """))
                .andExpect(status().isUnauthorized());

        MvcResult loginResult = mvc.perform(post("/api/auth/login").session(anonymousSession)
                .header("X-CSRF-TOKEN", csrfToken)
                .contentType(MediaType.APPLICATION_JSON).content(login))
                .andExpect(status().isOk()).andReturn();
        var session = (org.springframework.mock.web.MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());

        MvcResult categoryResult = mvc.perform(post("/api/library/categories").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Tecnologia da Informação","description":"Área principal"}
                        """)).andExpect(status().isCreated()).andReturn();
        String categoryJson = categoryResult.getResponse().getContentAsString();
        String categoryId = categoryJson.substring(7, categoryJson.indexOf(',') - 1);

        MvcResult disciplineResult = mvc.perform(post("/api/library/disciplines").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Banco de Dados","description":"SQL e modelagem"}
                        """)).andExpect(status().isCreated()).andReturn();
        String disciplineJson = disciplineResult.getResponse().getContentAsString();
        String disciplineId = disciplineJson.substring(7, disciplineJson.indexOf(',') - 1);

        mvc.perform(put("/api/library/categories/" + categoryId + "/disciplines/" + disciplineId)
                .with(csrf()).session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/library/categories/" + categoryId + "/disciplines").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Banco de Dados"));

        mvc.perform(delete("/api/library/categories/" + categoryId + "/disciplines/" + disciplineId)
                .with(csrf()).session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/library/categories/" + categoryId + "/disciplines").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());

        MvcResult parentAResult = mvc.perform(post("/api/library/contents").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Fundamentos de Banco de Dados","description":"Conceitos essenciais"}
                        """)).andExpect(status().isCreated()).andReturn();
        String parentA = parentAResult.getResponse().getContentAsString().substring(7,
                parentAResult.getResponse().getContentAsString().indexOf(',') - 1);
        MvcResult parentBResult = mvc.perform(post("/api/library/contents").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Modelagem de Dados","description":"Modelos e normalização"}
                        """)).andExpect(status().isCreated()).andReturn();
        String parentB = parentBResult.getResponse().getContentAsString().substring(7,
                parentBResult.getResponse().getContentAsString().indexOf(',') - 1);
        MvcResult childResult = mvc.perform(post("/api/library/contents").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Normalização","description":"Formas normais"}
                        """)).andExpect(status().isCreated()).andReturn();
        String child = childResult.getResponse().getContentAsString().substring(7,
                childResult.getResponse().getContentAsString().indexOf(',') - 1);

        MvcResult childDepthsResult = mvc.perform(get("/api/library/contents/" + child + "/depths").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(4)).andReturn();
        String childDepthsJson = childDepthsResult.getResponse().getContentAsString();
        String childBasicDepth = childDepthsJson.substring(childDepthsJson.indexOf("\"id\":\"") + 6,
                childDepthsJson.indexOf("\"", childDepthsJson.indexOf("\"id\":\"") + 6));
        MvcResult parentDepthsResult = mvc.perform(get("/api/library/contents/" + parentA + "/depths").session(session))
                .andExpect(status().isOk()).andReturn();
        String parentDepthsJson = parentDepthsResult.getResponse().getContentAsString();
        String parentBasicDepth = parentDepthsJson.substring(parentDepthsJson.indexOf("\"id\":\"") + 6,
                parentDepthsJson.indexOf("\"", parentDepthsJson.indexOf("\"id\":\"") + 6));
        mvc.perform(post("/api/library/depths/" + childBasicDepth + "/objectives").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"description":"Explicar as três primeiras formas normais"}
                        """.formatted(parentA))).andExpect(status().isCreated());
        mvc.perform(get("/api/library/depths/" + childBasicDepth + "/objectives").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].description").value("Explicar as três primeiras formas normais"));
        mvc.perform(put("/api/library/depths/" + childBasicDepth + "/prerequisites/" + parentBasicDepth)
                .with(csrf()).session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/library/depths/" + childBasicDepth + "/prerequisites").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(put("/api/library/depths/" + parentBasicDepth + "/prerequisites/" + childBasicDepth)
                .with(csrf()).session(session)).andExpect(status().isConflict());

        mvc.perform(put("/api/library/disciplines/" + disciplineId + "/contents/" + child)
                .with(csrf()).session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/library/disciplines/" + disciplineId + "/contents").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Normalização"));
        mvc.perform(put("/api/library/contents/" + parentA + "/children/" + child)
                .with(csrf()).session(session)).andExpect(status().isNoContent());
        mvc.perform(put("/api/library/contents/" + parentB + "/children/" + child)
                .with(csrf()).session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/library/contents/" + child + "/parents").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/library/contents/" + parentA + "/children").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Normalização"));
        mvc.perform(put("/api/library/contents/" + child + "/children/" + parentA)
                .with(csrf()).session(session)).andExpect(status().isConflict());

        mvc.perform(delete("/api/library/disciplines/" + disciplineId + "/contents/" + child)
                .with(csrf()).session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/library/contents/" + child).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Normalização"));
        mvc.perform(post("/api/library/contents/" + child + "/archive").with(csrf()).session(session))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/library/contents/" + child).session(session)).andExpect(status().isNotFound());
        mvc.perform(post("/api/library/contents/" + child + "/reactivate").with(csrf()).session(session))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/library/contents/" + child).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Normalização"));


        MvcResult materialResult = mvc.perform(post("/api/library/materials").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Fundamentos de SQL","type":"BOOK","authorOrganization":"Editora Exemplo",
                         "description":"Livro de referência","editionVersion":"2ª edição","languageCode":"pt-BR"}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.type").value("BOOK")).andReturn();
        String materialJson = materialResult.getResponse().getContentAsString();
        String materialId = materialJson.substring(materialJson.indexOf("\"id\":\"") + 6,
                materialJson.indexOf("\"", materialJson.indexOf("\"id\":\"") + 6));
        mvc.perform(put("/api/library/contents/" + child + "/materials/" + materialId).with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"role":"MAIN","sequenceOrder":1,"recommendationNote":"Leitura principal"}
                        """)).andExpect(status().isNoContent());
        mvc.perform(put("/api/library/contents/" + parentA + "/materials/" + materialId).with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"role":"COMPLEMENTARY","sequenceOrder":2}
                        """)).andExpect(status().isNoContent());
        mvc.perform(put("/api/library/depths/" + childBasicDepth + "/materials/" + materialId).with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"role":"MAIN","sequenceOrder":1}
                        """)).andExpect(status().isNoContent());
        mvc.perform(get("/api/library/contents/" + child + "/materials").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].role").value("MAIN"));
        mvc.perform(get("/api/library/contents/" + parentA + "/materials").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].role").value("COMPLEMENTARY"));
        mvc.perform(put("/api/library/materials/" + materialId + "/progress").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"status":"IN_PROGRESS","progressPercent":35}
                        """)).andExpect(status().isOk()).andExpect(jsonPath("$.progressPercent").value(35));
        mvc.perform(put("/api/library/contents/" + child + "/materials/" + materialId + "/progress").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"status":"COMPLETED","progressPercent":100}
                        """)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(delete("/api/library/contents/" + child + "/materials/" + materialId).with(csrf()).session(session))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/library/contents/" + child + "/materials").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/api/library/contents/" + child + "/materials/" + materialId + "/progress").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/library/materials/" + materialId + "/progress").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.progressPercent").value(35));
        mvc.perform(post("/api/library/materials/" + materialId + "/archive").with(csrf()).session(session))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/library/materials/" + materialId).session(session)).andExpect(status().isNotFound());
        mvc.perform(post("/api/library/materials/" + materialId + "/reactivate").with(csrf()).session(session))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/library/materials/" + materialId).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Fundamentos de SQL"));


        MvcResult contestResult = mvc.perform(post("/api/contests").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Concurso TCE-SP","organization":"Tribunal de Contas do Estado de São Paulo",
                         "positionTitle":"Auditor de TI","examiningBoard":"FGV","sphere":"STATE",
                         "administrativeStatus":"IN_STUDY","strategicPriority":1,"primary":true}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.primary").value(true)).andReturn();
        String contestJson=contestResult.getResponse().getContentAsString();
        String contestId=contestJson.substring(contestJson.indexOf("\"id\":\"")+6,contestJson.indexOf("\"",contestJson.indexOf("\"id\":\"")+6));
        MvcResult otherContestResult=mvc.perform(post("/api/contests").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Concurso Auditoria Municipal","administrativeStatus":"IN_STUDY","strategicPriority":3}
                        """)).andExpect(status().isCreated()).andReturn();
        String otherContestJson=otherContestResult.getResponse().getContentAsString();
        String otherContestId=otherContestJson.substring(otherContestJson.indexOf("\"id\":\"")+6,otherContestJson.indexOf("\"",otherContestJson.indexOf("\"id\":\"")+6));
        mvc.perform(put("/api/contests/"+otherContestId+"/primary").with(csrf()).session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/contests").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(otherContestId)).andExpect(jsonPath("$[0].primary").value(true));
        MvcResult noticeResult=mvc.perform(post("/api/contests/"+contestId+"/notices").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Edital de abertura","noticeNumber":"01/2026","publicationYear":2026}
                        """)).andExpect(status().isCreated()).andReturn();
        String noticeJson=noticeResult.getResponse().getContentAsString();
        String noticeId=noticeJson.substring(noticeJson.indexOf("\"id\":\"")+6,noticeJson.indexOf("\"",noticeJson.indexOf("\"id\":\"")+6));
        MvcResult versionOneResult=mvc.perform(post("/api/notices/"+noticeId+"/versions").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"versionLabel":"Publicação inicial","publicationDate":"2026-01-10"}
                        """)).andExpect(status().isCreated()).andReturn();
        String versionOneJson=versionOneResult.getResponse().getContentAsString();
        String versionOneId=versionOneJson.substring(versionOneJson.indexOf("\"id\":\"")+6,versionOneJson.indexOf("\"",versionOneJson.indexOf("\"id\":\"")+6));
        MvcResult itemOneResult=mvc.perform(post("/api/notice-versions/"+versionOneId+"/items").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"stableKey":"BD-01","itemType":"TOPIC","originalText":"Modelagem de dados","weight":2,"sequenceOrder":1}
                        """)).andExpect(status().isCreated()).andReturn();
        String itemOneJson=itemOneResult.getResponse().getContentAsString();
        String itemOneId=itemOneJson.substring(itemOneJson.indexOf("\"id\":\"")+6,itemOneJson.indexOf("\"",itemOneJson.indexOf("\"id\":\"")+6));
        mvc.perform(post("/api/notice-versions/"+versionOneId+"/publish").with(csrf()).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"));
        mvc.perform(put("/api/notice-versions/"+versionOneId+"/items/"+itemOneId).with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"stableKey":"BD-01","itemType":"TOPIC","originalText":"Texto alterado","weight":2,"sequenceOrder":1}
                        """)).andExpect(status().isConflict());
        MvcResult versionTwoResult=mvc.perform(post("/api/notices/"+noticeId+"/versions").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"versionLabel":"Retificação"}
                        """)).andExpect(status().isCreated()).andReturn();
        String versionTwoJson=versionTwoResult.getResponse().getContentAsString();
        String versionTwoId=versionTwoJson.substring(versionTwoJson.indexOf("\"id\":\"")+6,versionTwoJson.indexOf("\"",versionTwoJson.indexOf("\"id\":\"")+6));
        MvcResult versionTwoItemOneResult=mvc.perform(post("/api/notice-versions/"+versionTwoId+"/items").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"stableKey":"BD-01","itemType":"TOPIC","originalText":"Modelagem de dados e normalização","weight":2,"sequenceOrder":1}
                        """)).andExpect(status().isCreated()).andReturn();
        String versionTwoItemOneJson=versionTwoItemOneResult.getResponse().getContentAsString();
        String versionTwoItemOneId=versionTwoItemOneJson.substring(7,versionTwoItemOneJson.indexOf(',')-1);
        MvcResult versionTwoItemTwoResult=mvc.perform(post("/api/notice-versions/"+versionTwoId+"/items").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"stableKey":"BD-02","itemType":"TOPIC","originalText":"Banco de dados NoSQL","sequenceOrder":2}
                        """)).andExpect(status().isCreated()).andReturn();
        String versionTwoItemTwoJson=versionTwoItemTwoResult.getResponse().getContentAsString();
        String itemTwoId=versionTwoItemTwoJson.substring(7,versionTwoItemTwoJson.indexOf(',')-1);
        mvc.perform(post("/api/notice-versions/"+versionTwoId+"/publish").with(csrf()).session(session))
                .andExpect(status().isOk());
        mvc.perform(get("/api/notice-versions/compare").param("before",versionOneId).param("after",versionTwoId).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].changeType").value("CHANGED"));
        mvc.perform(get("/api/notice-versions/"+versionOneId+"/items").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].originalText").value("Modelagem de dados"));

        MvcResult mappingResult=mvc.perform(post("/api/notice-versions/"+versionOneId+"/items/"+itemOneId+"/mappings").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","requiredDepthId":"%s","importanceWeight":1.5,
                         "status":"CONFIRMED","origin":"MANUAL","confidence":0.95,"notes":"Mapeamento validado"}
                        """.formatted(child,childBasicDepth))).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("CONFIRMED")).andReturn();
        String mappingJson=mappingResult.getResponse().getContentAsString();
        String mappingId=mappingJson.substring(mappingJson.indexOf("\"id\":\"")+6,mappingJson.indexOf("\"",mappingJson.indexOf("\"id\":\"")+6));
        mvc.perform(post("/api/notice-versions/"+versionOneId+"/items/"+itemOneId+"/mappings").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","status":"CONFIRMED","origin":"MANUAL"}
                        """.formatted(parentA))).andExpect(status().isCreated());
        mvc.perform(get("/api/notice-versions/"+versionOneId+"/items/"+itemOneId+"/mappings").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(post("/api/notice-versions/"+versionOneId+"/items/"+itemOneId+"/mappings").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","requiredDepthId":"%s","status":"CONFIRMED","origin":"MANUAL"}
                        """.formatted(child,parentBasicDepth))).andExpect(status().isBadRequest());
        mvc.perform(put("/api/notice-mappings/"+mappingId).with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","requiredDepthId":"%s","importanceWeight":2,
                         "status":"REJECTED","origin":"MANUAL","confidence":0.8,"notes":"Revisar posteriormente"}
                        """.formatted(child,childBasicDepth))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(get("/api/contents/"+child+"/notice-mappings").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(delete("/api/notice-mappings/"+mappingId).with(csrf()).session(session)).andExpect(status().isNoContent());
        mvc.perform(post("/api/notice-versions/"+versionTwoId+"/items/"+versionTwoItemOneId+"/mappings").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","importanceWeight":2,"status":"CONFIRMED","origin":"MANUAL"}
                        """.formatted(child))).andExpect(status().isCreated());
        mvc.perform(post("/api/notice-versions/"+versionTwoId+"/items/"+itemTwoId+"/mappings").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","status":"SUGGESTED","origin":"SYSTEM","confidence":0.65}
                        """.formatted(parentA))).andExpect(status().isCreated());
        mvc.perform(get("/api/notice-versions/"+versionTwoId+"/coverage").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalLeafCount").value(2))
                .andExpect(jsonPath("$.mappedLeafCount").value(1)).andExpect(jsonPath("$.percentage").value(66.67))
                .andExpect(jsonPath("$.weightingMethod").value("OFFICIAL_WEIGHT_WITH_UNIT_FALLBACK"))
                .andExpect(jsonPath("$.items[1].suggestedMappings").value(1));
        mvc.perform(get("/api/contests/"+contestId+"/coverage").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.notices.length()").value(1));



        MvcResult primaryGoalResult=mvc.perform(post("/api/profile/goals").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Auditor de TI","area":"Tecnologia","priority":1,"status":"ACTIVE","primary":true}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.primary").value(true)).andReturn();
        String primaryGoalJson=primaryGoalResult.getResponse().getContentAsString();
        String primaryGoalId=primaryGoalJson.substring(7,primaryGoalJson.indexOf(',')-1);
        MvcResult secondaryGoalResult=mvc.perform(post("/api/profile/goals").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Engenharia de Software","area":"Tecnologia","priority":2,"status":"ACTIVE"}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.primary").value(false)).andReturn();
        String secondaryGoalJson=secondaryGoalResult.getResponse().getContentAsString();
        String secondaryGoalId=secondaryGoalJson.substring(7,secondaryGoalJson.indexOf(',')-1);
        mvc.perform(put("/api/profile/goals/"+secondaryGoalId+"/primary").with(csrf()).session(session))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/profile/goals").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(secondaryGoalId)).andExpect(jsonPath("$[0].primary").value(true));
        mvc.perform(put("/api/profile/availability").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"availabilityType":"HYBRID","weeklyMaxMinutes":1200,"dailyTargetMinutes":120,
                         "dailyMaxMinutes":180,"bufferPercent":15}
                        """)).andExpect(status().isOk()).andExpect(jsonPath("$.bufferPercent").value(15));
        mvc.perform(put("/api/profile/availability").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"availabilityType":"FIXED","weeklyMaxMinutes":1200,"dailyTargetMinutes":200,
                         "dailyMaxMinutes":180,"bufferPercent":15}
                        """)).andExpect(status().isBadRequest());
        MvcResult windowResult=mvc.perform(post("/api/profile/availability/windows").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"dayOfWeek":1,"startTime":"08:00:00","endTime":"10:00:00","preference":"PREFERRED"}
                        """)).andExpect(status().isCreated()).andReturn();
        mvc.perform(post("/api/profile/availability/windows").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"dayOfWeek":1,"startTime":"09:00:00","endTime":"11:00:00","preference":"POSSIBLE"}
                        """)).andExpect(status().isBadRequest());
        mvc.perform(put("/api/profile/availability/rest-days").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"dayOfWeek":7,"rest":true}
                        """)).andExpect(status().isNoContent());
        mvc.perform(post("/api/profile/availability/windows").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"dayOfWeek":7,"startTime":"09:00:00","endTime":"11:00:00","preference":"POSSIBLE"}
                        """)).andExpect(status().isBadRequest());
        MvcResult exceptionResult=mvc.perform(post("/api/profile/availability/exceptions").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"date":"2026-12-25","type":"UNAVAILABLE","note":"Feriado"}
                        """)).andExpect(status().isCreated()).andReturn();
        mvc.perform(post("/api/profile/availability/exceptions").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"date":"2026-12-25","type":"ADDITIONAL","startTime":"10:00:00","endTime":"12:00:00"}
                        """)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/profile/availability/exceptions").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"date":"2026-12-26","type":"ADDITIONAL","startTime":"10:00:00","endTime":"12:00:00"}
                        """)).andExpect(status().isCreated());
        mvc.perform(get("/api/profile/availability/exceptions").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));


        MvcResult studyGoalResult=mvc.perform(post("/api/study-goals").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contestId":"%s","contentId":"%s","title":"Carga semanal de estudos","type":"TIME",
                         "periodType":"WEEKLY","startDate":"2026-12-14","endDate":"2026-12-20",
                         "targetValue":600,"unit":"MINUTES"}
                        """.formatted(contestId,child))).andExpect(status().isCreated()).andReturn();
        String studyGoalJson=studyGoalResult.getResponse().getContentAsString();
        String studyGoalId=studyGoalJson.substring(7,studyGoalJson.indexOf(',')-1);
        MvcResult subGoalResult=mvc.perform(post("/api/study-goals").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"parentGoalId":"%s","contentId":"%s","title":"Estudar normalização","type":"CONTENT",
                         "periodType":"CUSTOM","startDate":"2026-12-14","endDate":"2026-12-20",
                         "targetValue":3,"unit":"ITEMS"}
                        """.formatted(studyGoalId,child))).andExpect(status().isCreated()).andReturn();
        String subGoalJson=subGoalResult.getResponse().getContentAsString();
        String subGoalId=subGoalJson.substring(7,subGoalJson.indexOf(',')-1);
        mvc.perform(get("/api/study-goals/"+studyGoalId+"/children").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/study-goals").param("status","ACTIVE").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(post("/api/study-goals/"+studyGoalId+"/progress").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"measuredValue":120,"note":"Estudo de teoria","measuredAt":"2026-12-15T12:00:00Z"}
                        """)).andExpect(status().isCreated());
        mvc.perform(post("/api/study-goals/"+studyGoalId+"/progress").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"measuredValue":90,"note":"Resolução de questões","measuredAt":"2026-12-16T12:00:00Z"}
                        """)).andExpect(status().isCreated());
        mvc.perform(get("/api/study-goals/"+studyGoalId).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.currentProgress").value(210))
                .andExpect(jsonPath("$.completionPercent").value(35.00));
        mvc.perform(get("/api/study-goals/"+studyGoalId+"/progress").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        MvcResult firstPlanResult=mvc.perform(post("/api/study-plans/generate").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"weekStart":"2026-12-14"}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.items.length()").value(2)).andExpect(jsonPath("$.plannedMinutes").value(100)).andReturn();
        String firstPlanJson=firstPlanResult.getResponse().getContentAsString();
        String firstPlanId=firstPlanJson.substring(firstPlanJson.indexOf("\"id\":\"")+6,firstPlanJson.indexOf("\"",firstPlanJson.indexOf("\"id\":\"")+6));
        int firstItemStart=firstPlanJson.indexOf("\"items\":[{\"id\":\"")+16;
        String firstItemId=firstPlanJson.substring(firstItemStart,firstPlanJson.indexOf("\"",firstItemStart));
        // A second authenticated account must not be able to read or mutate another owner's plan,
        // plan item, activity, or study session by guessing their UUIDs.
        String secondUserId = jdbcTemplate.queryForObject("""
                INSERT INTO app.user_account(id,email,display_name,password_hash,enabled,created_at,updated_at)
                SELECT gen_random_uuid(),'second.user@example.com','Second User',password_hash,TRUE,now(),now()
                FROM app.user_account WHERE LOWER(email)='study.user@example.com'
                RETURNING id
                """, String.class);
        assertThat(secondUserId).isNotBlank();
        MvcResult secondCsrfResult = mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk()).andReturn();
        String secondCsrfJson = secondCsrfResult.getResponse().getContentAsString();
        String secondCsrfToken = secondCsrfJson.substring(secondCsrfJson.indexOf("\"token\":\"") + 9,
                secondCsrfJson.indexOf("\"", secondCsrfJson.indexOf("\"token\":\"") + 9));
        var secondAnonymousSession = (org.springframework.mock.web.MockHttpSession) secondCsrfResult.getRequest().getSession(false);
        MvcResult secondLoginResult = mvc.perform(post("/api/auth/login").session(secondAnonymousSession)
                .header("X-CSRF-TOKEN", secondCsrfToken).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"second.user@example.com\",\"password\":\"a-long-test-password-2026\"}"))
                .andExpect(status().isOk()).andReturn();
        var secondSession = (org.springframework.mock.web.MockHttpSession) secondLoginResult.getRequest().getSession(false);
        assertThat(secondSession).isNotNull();
        // Dashboard aggregates must be owner-scoped and must not accept another owner's contest filter.
        mvc.perform(get("/api/dashboard/overview").param("from","2026-12-14").param("to","2099-12-31")
                .session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.plannedMinutes").value(0))
                .andExpect(jsonPath("$.activityCount").value(0)).andExpect(jsonPath("$.questionCount").value(0))
                .andExpect(jsonPath("$.correctCount").value(0)).andExpect(jsonPath("$.activeSeconds").value(0));
        mvc.perform(get("/api/dashboard/overview").param("from","2026-12-14").param("to","2099-12-31")
                .param("contestId",contestId).session(secondSession))
                .andExpect(status().isNotFound());

        // Rest-day preferences are private to the owning profile.
        mvc.perform(get("/api/profile/availability/rest-days").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/api/profile/availability").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.availabilityType").value("HYBRID"))
                .andExpect(jsonPath("$.weeklyMaxMinutes").value(0));
        mvc.perform(put("/api/profile/availability").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"availabilityType":"FLEXIBLE","weeklyMaxMinutes":600,"dailyTargetMinutes":60,
                         "dailyMaxMinutes":120,"bufferPercent":10}
                        """)).andExpect(status().isOk());
        mvc.perform(get("/api/profile/availability").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.availabilityType").value("HYBRID"))
                .andExpect(jsonPath("$.weeklyMaxMinutes").value(1200));
        mvc.perform(put("/api/profile/availability/rest-days").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"dayOfWeek":1,"rest":true}
                        """)).andExpect(status().isNoContent());
        mvc.perform(get("/api/profile/availability/rest-days").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0]").value(1));
        mvc.perform(get("/api/profile/availability/rest-days").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0]").value(7));
        // Professional-profile goals are private to their owner across update, primary and archive operations.
        mvc.perform(put("/api/profile/goals/"+primaryGoalId).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Meta alterada indevidamente","area":"Tecnologia","priority":1,"status":"ACTIVE"}
                        """)).andExpect(status().isNotFound());
        mvc.perform(put("/api/profile/goals/"+secondaryGoalId+"/primary").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/profile/goals/"+primaryGoalId+"/archive").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        String windowJson=windowResult.getResponse().getContentAsString();
        String windowId=windowJson.substring(windowJson.indexOf("\"id\":\"")+6,
                windowJson.indexOf("\"",windowJson.indexOf("\"id\":\"")+6));
        String exceptionJson=exceptionResult.getResponse().getContentAsString();
        String exceptionId=exceptionJson.substring(exceptionJson.indexOf("\"id\":\"")+6,
                exceptionJson.indexOf("\"",exceptionJson.indexOf("\"id\":\"")+6));
        mvc.perform(delete("/api/profile/availability/windows/"+windowId).with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/profile/availability/exceptions/"+exceptionId).with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/profile/availability/windows").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"dayOfWeek":2,"startTime":"08:00:00","endTime":"09:00:00","preference":"PREFERRED"}
                        """)).andExpect(status().isCreated());
        mvc.perform(post("/api/profile/availability/exceptions").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"date":"2026-12-27","type":"UNAVAILABLE","note":"Exceção do segundo usuário"}
                        """)).andExpect(status().isCreated());
        mvc.perform(get("/api/profile/availability/windows").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/profile/availability/exceptions").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/contests/"+contestId+"/notices").session(secondSession))
                .andExpect(status().isNotFound());

        // Cross-owner mutations must be rejected for contests, notices and notice versions.
        mvc.perform(put("/api/contests/"+contestId).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Concurso alterado","organization":"Órgão","positionTitle":"Cargo TI",
                         "examiningBoard":"FGV","sphere":"STATE","location":"SP",
                         "administrativeStatus":"ACTIVE","strategicPriority":1}
                        """)).andExpect(status().isNotFound());
        mvc.perform(put("/api/contests/"+contestId+"/primary").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/contests/"+contestId+"/archive").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/contests/"+contestId+"/reactivate").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/contests/"+contestId+"/notices").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Tentativa\",\"noticeNumber\":\"99/2026\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/notices/"+noticeId+"/versions").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("{\"versionLabel\":\"Tentativa de versão\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/notice-versions/"+versionTwoId+"/items").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"stableKey":"FOREIGN-01","itemType":"TOPIC","originalText":"Item indevido","weight":1,"sequenceOrder":99}
                        """)).andExpect(status().isNotFound());
        mvc.perform(put("/api/notice-versions/"+versionTwoId+"/items/"+versionTwoItemOneId).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"stableKey":"BD-01","itemType":"TOPIC","originalText":"Texto indevidamente alterado","weight":2,"sequenceOrder":1}
                        """)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/notice-versions/"+versionTwoId+"/items/"+versionTwoItemOneId).with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/notice-versions/"+versionTwoId+"/publish").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/notices/"+noticeId+"/versions").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/notice-versions/"+versionOneId+"/items").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/notice-versions/"+versionOneId+"/mappings").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/notice-versions/"+versionOneId+"/items/"+itemOneId+"/mappings").session(secondSession))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/notice-versions/"+versionOneId+"/items/"+itemOneId+"/mappings").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","status":"CONFIRMED","origin":"MANUAL"}
                        """.formatted(child))).andExpect(status().isNotFound());
        mvc.perform(get("/api/contents/"+child+"/notice-mappings").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/notice-versions/compare").param("before",versionOneId).param("after",versionTwoId)
                .session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(put("/api/notice-mappings/"+mappingId).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","status":"CONFIRMED","origin":"MANUAL"}
                        """.formatted(child))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/notice-mappings/"+mappingId).with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        // A user must not create study goals linked to another owner's parent goal, contest,
        // discipline, or learning content.
        mvc.perform(post("/api/study-goals").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"parentGoalId":"%s","title":"Meta filha indevida","type":"CONTENT",
                         "periodType":"CUSTOM","startDate":"2026-12-14","endDate":"2026-12-20",
                         "targetValue":1,"unit":"ITEMS"}
                        """.formatted(studyGoalId))).andExpect(status().isNotFound());
        mvc.perform(post("/api/study-goals").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contestId":"%s","title":"Meta de concurso alheio","type":"TIME",
                         "periodType":"CUSTOM","startDate":"2026-12-14","endDate":"2026-12-20",
                         "targetValue":60,"unit":"MINUTES"}
                        """.formatted(contestId))).andExpect(status().isNotFound());
        mvc.perform(post("/api/study-goals").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"disciplineId":"%s","title":"Meta de disciplina alheia","type":"CONTENT",
                         "periodType":"CUSTOM","startDate":"2026-12-14","endDate":"2026-12-20",
                         "targetValue":1,"unit":"ITEMS"}
                        """.formatted(disciplineId))).andExpect(status().isNotFound());
        mvc.perform(post("/api/study-goals").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","title":"Meta de conteúdo alheio","type":"CONTENT",
                         "periodType":"CUSTOM","startDate":"2026-12-14","endDate":"2026-12-20",
                         "targetValue":1,"unit":"ITEMS"}
                        """.formatted(child))).andExpect(status().isNotFound());
        // Updating an owner's study goal must also reject foreign contest, discipline, and content links.
        MvcResult secondOwnedGoalResult = mvc.perform(post("/api/study-goals").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Meta própria do segundo usuário","type":"TIME","periodType":"CUSTOM",
                         "startDate":"2026-12-14","endDate":"2026-12-20","targetValue":60,"unit":"MINUTES"}
                        """)).andExpect(status().isCreated()).andReturn();
        String secondOwnedGoalJson = secondOwnedGoalResult.getResponse().getContentAsString();
        String secondOwnedGoalId = secondOwnedGoalJson.substring(secondOwnedGoalJson.indexOf("\"id\":\"") + 6,
                secondOwnedGoalJson.indexOf("\"", secondOwnedGoalJson.indexOf("\"id\":\"") + 6));
        String updateGoalTemplate = """
                {"contestId":%s,"disciplineId":%s,"contentId":%s,"title":"Meta atualizada",
                 "type":"TIME","periodType":"CUSTOM","startDate":"2026-12-14","endDate":"2026-12-20",
                 "targetValue":60,"unit":"MINUTES","status":"ACTIVE"}
                """;
        mvc.perform(put("/api/study-goals/"+secondOwnedGoalId).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content(updateGoalTemplate.formatted("\""+contestId+"\"", "null", "null")))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/study-goals/"+secondOwnedGoalId).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content(updateGoalTemplate.formatted("null", "\""+disciplineId+"\"", "null")))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/study-goals/"+secondOwnedGoalId).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content(updateGoalTemplate.formatted("null", "null", "\""+child+"\"")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/study-goals").param("contestId",contestId).session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/study-goals").param("disciplineId",disciplineId).session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/study-goals").param("contentId",child).session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/study-goals/"+studyGoalId+"/children").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/study-goals/"+studyGoalId+"/progress").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/study-goals/"+studyGoalId+"/progress").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"measuredValue":1,"note":"tentativa de acesso cruzado"}
                        """)).andExpect(status().isNotFound());

        // Cross-owner reads must not disclose library, material, contest, or goal resources.
        mvc.perform(get("/api/profile/goals").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/profile/availability/windows").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/profile/availability/exceptions").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/library/contents/"+child+"/depths").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/depths/"+childBasicDepth+"/objectives").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/depths/"+childBasicDepth+"/prerequisites").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/notice-versions/"+versionTwoId+"/coverage").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/contests/"+contestId+"/coverage").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/categories/"+categoryId+"/disciplines").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/contents/"+child).session(secondSession))
                .andExpect(status().isNotFound());

        mvc.perform(put("/api/library/contents/"+child).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Conteúdo alterado\",\"description\":\"Tentativa\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/library/contents/"+child+"/archive").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/library/contents/"+child+"/reactivate").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/materials/"+materialId).session(secondSession))
                .andExpect(status().isNotFound());

        mvc.perform(put("/api/library/materials/"+materialId).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Material alterado","type":"BOOK","authorOrganization":"Editora",
                         "description":"Tentativa","editionVersion":"3","languageCode":"pt-BR"}
                        """)).andExpect(status().isNotFound());
        mvc.perform(post("/api/library/materials/"+materialId+"/archive").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/library/materials/"+materialId+"/reactivate").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());

        // Cross-owner writes must also be rejected for library relationships and progress.
        mvc.perform(put("/api/library/contents/"+child+"/materials/"+materialId).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MAIN\",\"sequenceOrder\":9}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/library/contents/"+child+"/materials/"+materialId).with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/materials/"+materialId+"/progress").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/library/materials/"+materialId+"/progress").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\",\"progressPercent\":100}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/contents/"+child+"/materials/"+materialId+"/progress").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/library/contents/"+child+"/materials/"+materialId+"/progress").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\",\"progressPercent\":100}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/library/categories/"+categoryId+"/disciplines/"+disciplineId)
                .with(csrf()).session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/library/categories/"+categoryId+"/disciplines/"+disciplineId)
                .with(csrf()).session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(put("/api/library/disciplines/"+disciplineId+"/contents/"+child)
                .with(csrf()).session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/library/disciplines/"+disciplineId+"/contents/"+child)
                .with(csrf()).session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(put("/api/library/contents/"+parentA+"/children/"+child)
                .with(csrf()).session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/library/contents/"+parentA+"/children/"+child)
                .with(csrf()).session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(put("/api/library/depths/"+childBasicDepth+"/materials/"+materialId)
                .with(csrf()).session(secondSession).contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"MAIN\",\"sequenceOrder\":8}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/materials/"+materialId+"/reading-position").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/materials/"+materialId+"/reading-sessions/current").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/materials/"+materialId+"/reading-sessions").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/materials/"+materialId+"/annotations").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/library/materials/"+materialId+"/reading-position").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"pageNumber":3,"progressPercent":25}
                        """)).andExpect(status().isNotFound());
        mvc.perform(post("/api/library/materials/"+materialId+"/annotations").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"pageNumber":3,"body":"tentativa de acesso cruzado"}
                        """)).andExpect(status().isNotFound());
        // A session ID must be bound to the material in the URL, even for the same owner.
        MvcResult otherMaterialResult=mvc.perform(post("/api/library/materials").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Outro material de teste","type":"ARTICLE","languageCode":"pt-BR"}
                        """)).andExpect(status().isCreated()).andReturn();
        String otherMaterialJson=otherMaterialResult.getResponse().getContentAsString();
        int otherMaterialIdStart=otherMaterialJson.indexOf("\"id\":\"")+6;
        String otherMaterialId=otherMaterialJson.substring(otherMaterialIdStart,
                otherMaterialJson.indexOf("\"",otherMaterialIdStart));
        // Owner-created reading sessions and annotations must not be mutable by another account.
        MvcResult readingSessionResult=mvc.perform(post("/api/library/materials/"+materialId+"/reading-sessions")
                .with(csrf()).session(session)).andExpect(status().isCreated()).andReturn();
        String readingSessionJson=readingSessionResult.getResponse().getContentAsString();
        int readingSessionIdStart=readingSessionJson.indexOf("\"id\":\"")+6;
        String readingSessionId=readingSessionJson.substring(readingSessionIdStart,
                readingSessionJson.indexOf("\"",readingSessionIdStart));
        mvc.perform(post("/api/library/materials/"+materialId+"/reading-sessions/"+readingSessionId+"/pause")
                .with(csrf()).session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(post("/api/library/materials/"+materialId+"/reading-sessions/"+readingSessionId+"/resume")
                .with(csrf()).session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(post("/api/library/materials/"+materialId+"/reading-sessions/"+readingSessionId+"/finish")
                .with(csrf()).session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(post("/api/library/materials/"+otherMaterialId+"/reading-sessions/"+readingSessionId+"/pause")
                .with(csrf()).session(session)).andExpect(status().isNotFound());
        mvc.perform(post("/api/library/materials/"+materialId+"/reading-sessions/"+readingSessionId+"/pause")
                .with(csrf()).session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAUSED"));
        mvc.perform(post("/api/library/materials/"+otherMaterialId+"/reading-sessions/"+readingSessionId+"/resume")
                .with(csrf()).session(session)).andExpect(status().isNotFound());
        mvc.perform(post("/api/library/materials/"+materialId+"/reading-sessions/"+readingSessionId+"/resume")
                .with(csrf()).session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RUNNING"));
        mvc.perform(post("/api/library/materials/"+otherMaterialId+"/reading-sessions/"+readingSessionId+"/finish")
                .with(csrf()).session(session)).andExpect(status().isNotFound());
        mvc.perform(post("/api/library/materials/"+materialId+"/reading-sessions/"+readingSessionId+"/finish")
                .with(csrf()).session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        MvcResult annotationResult=mvc.perform(post("/api/library/materials/"+materialId+"/annotations")
                .with(csrf()).session(session).contentType(MediaType.APPLICATION_JSON).content("""
                        {"pageNumber":4,"body":"Anotação privada do proprietário"}
                        """)).andExpect(status().isCreated()).andReturn();
        String annotationJson=annotationResult.getResponse().getContentAsString();
        int annotationIdStart=annotationJson.indexOf("\"id\":\"")+6;
        String annotationId=annotationJson.substring(annotationIdStart,annotationJson.indexOf("\"",annotationIdStart));
        mvc.perform(put("/api/library/materials/"+materialId+"/annotations/"+annotationId)
                .with(csrf()).session(secondSession).contentType(MediaType.APPLICATION_JSON).content("""
                        {"pageNumber":5,"body":"alteração indevida"}
                        """)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/library/materials/"+materialId+"/annotations/"+annotationId)
                .with(csrf()).session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(get("/api/contests/"+contestId).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/study-goals/"+studyGoalId).session(secondSession))
                .andExpect(status().isNotFound());

        mvc.perform(put("/api/study-goals/"+studyGoalId).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contestId":"%s","contentId":"%s","title":"Meta alterada","type":"TIME",
                         "periodType":"WEEKLY","startDate":"2026-12-14","endDate":"2026-12-20",
                         "targetValue":600,"unit":"MINUTES","status":"ACTIVE"}
                        """.formatted(contestId,child))).andExpect(status().isNotFound());
        mvc.perform(post("/api/study-goals/"+studyGoalId+"/archive").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/study-goals/"+studyGoalId+"/progress").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("{\"measuredValue\":1,\"note\":\"Tentativa\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/study-plans/"+firstPlanId).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/study-plans/"+firstPlanId+"/items/"+firstItemId).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"plannedDate":"2026-12-14","plannedMinutes":25}
                        """)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/study-plans/"+firstPlanId+"/items/"+firstItemId).with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/study-plans/"+firstPlanId+"/approve").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/study-plans/"+firstPlanId+"/activities").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/study-plans/"+firstPlanId+"/items/"+firstItemId).with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"plannedDate":"2026-12-14","plannedMinutes":45,"sequenceOrder":4}
                        """)).andExpect(status().isOk())
                .andExpect(jsonPath("$.plannedMinutes").value(95))
                .andExpect(jsonPath("$.items.length()").value(2));
        mvc.perform(put("/api/study-plans/"+firstPlanId+"/items/"+firstItemId).with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"plannedDate":"2026-12-14","plannedMinutes":50,"sequenceOrder":0}
                        """)).andExpect(status().isOk())
                .andExpect(jsonPath("$.plannedMinutes").value(100));
        mvc.perform(post("/api/study-plans/"+firstPlanId+"/approve").with(csrf()).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(put("/api/study-plans/"+firstPlanId+"/items/"+firstItemId).with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"plannedDate":"2026-12-14","plannedMinutes":25}
                        """)).andExpect(status().isConflict());
        mvc.perform(delete("/api/study-plans/"+firstPlanId+"/items/"+firstItemId).with(csrf()).session(session))
                .andExpect(status().isConflict());

        MvcResult activitiesResult=mvc.perform(post("/api/study-plans/"+firstPlanId+"/activities").with(csrf()).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2)).andReturn();
        String activitiesJson=activitiesResult.getResponse().getContentAsString();
        int activityIdStart=activitiesJson.indexOf("id")+5;
        String activityId=activitiesJson.substring(activityIdStart,activitiesJson.indexOf(",",activityIdStart)-1);
        mvc.perform(post("/api/study-plans/"+firstPlanId+"/activities").with(csrf()).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        MvcResult sessionResult=mvc.perform(post("/api/activities/"+activityId+"/sessions").with(csrf()).session(session))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("RUNNING")).andReturn();
        String sessionJson=sessionResult.getResponse().getContentAsString();
        int sessionIdStart=sessionJson.indexOf("id")+5;
        String sessionId=sessionJson.substring(sessionIdStart,sessionJson.indexOf(",",sessionIdStart)-1);
        mvc.perform(get("/api/activities/"+activityId).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/activities/"+activityId+"/current-session").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/study-sessions/"+sessionId).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/activities/"+activityId+"/status").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/activities/"+activityId+"/sessions").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/study-sessions/"+sessionId+"/heartbeat").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/study-sessions/"+sessionId+"/pause").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/study-sessions/"+sessionId+"/resume").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/study-sessions/"+sessionId+"/finish").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/activities/"+activityId+"/sessions").with(csrf()).session(session))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/study-sessions/"+sessionId+"/pause").with(csrf()).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAUSED"));
        mvc.perform(post("/api/study-sessions/"+sessionId+"/resume").with(csrf()).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RUNNING"));
        mvc.perform(post("/api/study-sessions/"+sessionId+"/finish").with(csrf()).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/activities/"+activityId).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // Simulate a browser/process interruption: the heartbeat is three minutes old,
        // while the last active segment contains exactly one minute of study time.
        MvcResult interruptedSessionResult=mvc.perform(post("/api/activities/"+activityId+"/sessions")
                .with(csrf()).session(session)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RUNNING")).andReturn();
        String interruptedSessionJson=interruptedSessionResult.getResponse().getContentAsString();
        int interruptedIdStart=interruptedSessionJson.indexOf("\"id\":\"")+6;
        String interruptedSessionId=interruptedSessionJson.substring(interruptedIdStart,
                interruptedSessionJson.indexOf("\"",interruptedIdStart));
        jdbcTemplate.update("""
                UPDATE app.study_session
                SET started_at=now() - interval '4 minutes',
                    last_heartbeat_at=now() - interval '3 minutes'
                WHERE id=?::uuid
                """,interruptedSessionId);
        jdbcTemplate.update("""
                UPDATE app.study_session_segment
                SET started_at=now() - interval '4 minutes'
                WHERE session_id=?::uuid AND ended_at IS NULL
                """,interruptedSessionId);
        mvc.perform(get("/api/study-sessions/"+interruptedSessionId).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAUSED"))
                .andExpect(jsonPath("$.activeSeconds").value(60));
        Integer closedSegments=jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM app.study_session_segment
                WHERE session_id=?::uuid AND ended_at IS NOT NULL
                  AND ended_at=(SELECT last_heartbeat_at FROM app.study_session WHERE id=?::uuid)
                """,Integer.class,interruptedSessionId,interruptedSessionId);
        assertThat(closedSegments).isEqualTo(1);
        // Recovery is idempotent: concurrent reads must not double-close or extend the segment.
        var recoveryPool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var recoveryStart = new java.util.concurrent.CountDownLatch(1);
            var recoveryOne = recoveryPool.submit(() -> {
                recoveryStart.await();
                return mvc.perform(get("/api/study-sessions/"+interruptedSessionId).session(session))
                        .andReturn().getResponse().getStatus();
            });
            var recoveryTwo = recoveryPool.submit(() -> {
                recoveryStart.await();
                return mvc.perform(get("/api/study-sessions/"+interruptedSessionId).session(session))
                        .andReturn().getResponse().getStatus();
            });
            recoveryStart.countDown();
            assertThat(recoveryOne.get()).isEqualTo(200);
            assertThat(recoveryTwo.get()).isEqualTo(200);
        } finally {
            recoveryPool.shutdownNow();
        }
        mvc.perform(get("/api/study-sessions/"+interruptedSessionId).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAUSED"))
                .andExpect(jsonPath("$.activeSeconds").value(60));
        Integer concurrentlyClosedSegments=jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM app.study_session_segment
                WHERE session_id=?::uuid AND ended_at IS NOT NULL
                """,Integer.class,interruptedSessionId);
        assertThat(concurrentlyClosedSegments).isEqualTo(1);

        // A manually paused session must remain untouched by stale-session recovery.
        MvcResult manualPauseResult=mvc.perform(post("/api/activities/"+activityId+"/sessions")
                .with(csrf()).session(session)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RUNNING")).andReturn();
        String manualPauseJson=manualPauseResult.getResponse().getContentAsString();
        int manualPauseIdStart=manualPauseJson.indexOf("\"id\":\"")+6;
        String manualPauseSessionId=manualPauseJson.substring(manualPauseIdStart,
                manualPauseJson.indexOf("\"",manualPauseIdStart));
        mvc.perform(post("/api/study-sessions/"+manualPauseSessionId+"/pause").with(csrf()).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAUSED"));
        jdbcTemplate.update("""
                UPDATE app.study_session
                SET started_at=now() - interval '4 minutes',
                    last_heartbeat_at=now() - interval '3 minutes'
                WHERE id=?::uuid
                """,manualPauseSessionId);
        mvc.perform(get("/api/study-sessions/"+manualPauseSessionId).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAUSED"));
        Integer manuallyClosedSegments=jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM app.study_session_segment
                WHERE session_id=?::uuid AND ended_at IS NOT NULL
                  AND ended_at > now() - interval '90 seconds'
                """,Integer.class,manualPauseSessionId);
        assertThat(manuallyClosedSegments).isEqualTo(1);

        mvc.perform(post("/api/activities/"+activityId+"/question-results").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"questionCount":10,"correctCount":8,"incorrectCount":2,"source":"Simulado manual"}
                        """)).andExpect(status().isCreated());
        mvc.perform(post("/api/activities/"+activityId+"/question-results").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"questionCount":5,"correctCount":4,"incorrectCount":1,"source":"Revisão"}
                        """)).andExpect(status().isCreated());
        mvc.perform(post("/api/activities/"+activityId+"/question-results").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"questionCount":4,"correctCount":3,"incorrectCount":2}
                        """)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/activities/"+activityId+"/self-assessments").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"difficulty":3,"perceivedPerformance":4,"confidence":3,"notes":"Boa compreensão"}
                        """)).andExpect(status().isCreated());
        mvc.perform(get("/api/activities/"+activityId+"/learning-evidence").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.questionCount").value(15))
                .andExpect(jsonPath("$.correctCount").value(12)).andExpect(jsonPath("$.incorrectCount").value(3))
                .andExpect(jsonPath("$.accuracy").value(80.0)).andExpect(jsonPath("$.assessments.length()").value(1));
        mvc.perform(get("/api/learning-performance").param("contentId",child).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].questionCount").value(15))
                .andExpect(jsonPath("$[0].accuracy").value(80.0)).andExpect(jsonPath("$[0].assessmentCount").value(1));
        mvc.perform(get("/api/activities/"+activityId+"/learning-evidence").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/learning-performance").param("contentId",child).session(secondSession))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/dashboard/overview").param("from","2026-12-14").param("to","2099-12-31")
                .session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.plannedMinutes").value(100))
                .andExpect(jsonPath("$.activityCount").value(2)).andExpect(jsonPath("$.questionCount").value(15))
                .andExpect(jsonPath("$.correctCount").value(12)).andExpect(jsonPath("$.accuracy").value(80.0))
                .andExpect(jsonPath("$.activeSeconds").isNumber());

        MvcResult deckResult=mvc.perform(post("/api/flashcard-decks").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Banco de Dados","description":"Revisão de conceitos"}
                        """)).andExpect(status().isCreated()).andReturn();
        String deckJson=deckResult.getResponse().getContentAsString();
        String deckId=deckJson.substring(deckJson.indexOf("id")+5,deckJson.indexOf(",")-1);
        MvcResult cardResult=mvc.perform(post("/api/flashcards").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"cardType":"QUESTION_ANSWER","front":"O que é normalização?","back":"Processo de organização de dados."}
                        """)).andExpect(status().isCreated()).andReturn();
        String cardJson=cardResult.getResponse().getContentAsString();
        String cardId=cardJson.substring(cardJson.indexOf("id")+5,cardJson.indexOf(",")-1);
        // A second owner cannot read the card, its attempts, or see it through a foreign deck filter.
        mvc.perform(get("/api/flashcards/"+cardId).session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(get("/api/flashcards/"+cardId+"/attempts").session(secondSession)).andExpect(status().isNotFound());

        mvc.perform(put("/api/flashcards/"+cardId).with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"front":"Frente alterada por terceiro","back":"Resposta indevida","explanation":"Tentativa"}
                        """)).andExpect(status().isNotFound());
        mvc.perform(put("/api/flashcards/"+cardId+"/decks/"+deckId).with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/flashcards/"+cardId+"/contents/"+child).with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/flashcards/"+cardId+"/attempts").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"responseText":"Resposta indevida","rating":"AGAIN","confidence":1,"durationSeconds":10}
                        """)).andExpect(status().isNotFound());
        mvc.perform(get("/api/flashcards").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/flashcards").param("deckId",deckId).session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(put("/api/flashcards/"+cardId+"/decks/"+deckId).with(csrf()).session(session))
                .andExpect(status().isNoContent());
        mvc.perform(put("/api/flashcards/"+cardId+"/contents/"+child).with(csrf()).session(session))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/flashcards").param("deckId",deckId).param("contentId",child).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(post("/api/flashcards/"+cardId+"/attempts").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"responseText":"Conceito compreendido","rating":"GOOD","confidence":4,"durationSeconds":35}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.rating").value("GOOD"));
        mvc.perform(get("/api/flashcards/"+cardId+"/attempts").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/flashcards").param("dueOnly","true").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        MvcResult reviewResult=mvc.perform(post("/api/reviews").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","sourceActivityId":"%s","dueDate":"2099-01-01","modality":"ACTIVE_RECALL"}
                        """.formatted(child,activityId))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING")).andReturn();
        String reviewJson=reviewResult.getResponse().getContentAsString();
        String reviewId=reviewJson.substring(reviewJson.indexOf("id")+5,reviewJson.indexOf(",")-1);
        // Review creation must reject content and source activities owned by another account.
        mvc.perform(post("/api/reviews").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","dueDate":"2099-01-03","modality":"QUESTIONS"}
                        """.formatted(child))).andExpect(status().isNotFound());
        mvc.perform(post("/api/reviews").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","sourceActivityId":"%s","dueDate":"2099-01-03","modality":"QUESTIONS"}
                        """.formatted(child,activityId))).andExpect(status().isNotFound());

        // Nested library and notice analytics/list endpoints must also enforce owner scope.
        mvc.perform(get("/api/library/categories/"+categoryId+"/disciplines").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/contents/"+child+"/materials").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/depths/"+childBasicDepth+"/materials").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/materials/"+materialId+"/progress").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/notice-versions/"+versionOneId+"/mappings").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/notice-versions/"+versionOneId+"/coverage").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/contests/"+contestId+"/coverage").session(secondSession))
                .andExpect(status().isNotFound());

        // Reads of foreign content, hierarchy and depth relations must not disclose their existence.
        mvc.perform(get("/api/library/contents/"+child+"/depths").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/contents/"+child+"/parents").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/contents/"+child+"/children").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/depths/"+childBasicDepth+"/objectives").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/library/depths/"+childBasicDepth+"/prerequisites").session(secondSession))
                .andExpect(status().isNotFound());

        // Content-depth writes must enforce ownership for both content and depth identifiers.
        mvc.perform(post("/api/library/contents/"+child+"/depths/defaults").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/library/contents/"+child+"/depths").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"code":"CUSTOM","name":"Nível personalizado"}
                        """)).andExpect(status().isNotFound());
        mvc.perform(post("/api/library/depths/"+childBasicDepth+"/objectives").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"description":"Objetivo indevido"}
                        """)).andExpect(status().isNotFound());
        mvc.perform(put("/api/library/depths/"+childBasicDepth+"/prerequisites/"+parentBasicDepth)
                .with(csrf()).session(secondSession)).andExpect(status().isNotFound());
        mvc.perform(put("/api/library/depths/"+parentBasicDepth+"/prerequisites/"+childBasicDepth)
                .with(csrf()).session(secondSession)).andExpect(status().isNotFound());

        // A different owner cannot mutate a review or its schedule.
        mvc.perform(post("/api/reviews/"+reviewId+"/complete").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"performance":4,"difficulty":3,"confidence":3,"questionCount":5,
                         "correctCount":4,"durationMinutes":10,"notes":"Tentativa indevida"}
                        """)).andExpect(status().isNotFound());
        mvc.perform(put("/api/reviews/"+reviewId+"/postpone").with(csrf()).session(secondSession)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"dueDate":"2099-01-02"}
                        """)).andExpect(status().isNotFound());
        mvc.perform(post("/api/reviews/"+reviewId+"/cancel").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/reviews/"+reviewId).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/reviews/"+reviewId+"/attempts").session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/reviews/"+reviewId+"/cancel").with(csrf()).session(secondSession))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/reviews/"+reviewId+"/complete").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"performance":5,"difficulty":2,"confidence":4,"questionCount":10,
                         "correctCount":9,"durationMinutes":20,"notes":"Recuperação ativa"}
                        """)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/reviews/"+reviewId+"/attempts").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].performance").value(5));
        mvc.perform(get("/api/reviews").param("status","PENDING").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].intervalDays").value(3));
        mvc.perform(get("/api/activities").session(session).param("status","IN_PROGRESS"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        // Collection endpoints must remain owner-scoped, including when filtering by a foreign plan.
        mvc.perform(get("/api/study-plans").param("weekStart","2026-12-14").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/activities").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/activities").param("planId",firstPlanId).session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/reviews").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/flashcard-decks").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        MvcResult secondPlanResult=mvc.perform(post("/api/study-plans/generate").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"weekStart":"2026-12-14"}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.versionNumber").value(2))
                .andExpect(jsonPath("$.previousPlanId").value(firstPlanId)).andReturn();
        mvc.perform(get("/api/study-plans/"+firstPlanId).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.plannedMinutes").value(100))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].contentTitle").value("Normalização"));
        String secondPlanJson=secondPlanResult.getResponse().getContentAsString();
        assertThat(secondPlanJson).contains("\"generationReason\":\"REPLAN\"");
        assertThat(secondPlanJson).contains("\"previousPlanId\":\""+firstPlanId+"\"");
        mvc.perform(get("/api/study-plans").param("weekStart","2026-12-14").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].versionNumber").value(2))
                .andExpect(jsonPath("$[1].versionNumber").value(1));

        MvcResult secondReviewResult=mvc.perform(post("/api/reviews").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentId":"%s","dueDate":"2026-12-14","modality":"QUESTIONS"}
                        """.formatted(child))).andExpect(status().isCreated()).andReturn();
        String secondReviewJson=secondReviewResult.getResponse().getContentAsString();
        String secondReviewId=secondReviewJson.substring(secondReviewJson.indexOf("id")+5,secondReviewJson.indexOf(",")-1);
        MvcResult thirdPlanResult=mvc.perform(post("/api/study-plans/generate").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"weekStart":"2026-12-14"}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.versionNumber").value(3)).andReturn();
        String thirdPlanJson=thirdPlanResult.getResponse().getContentAsString();
        assertThat(thirdPlanJson).contains(secondReviewId);
        MvcResult fourthPlanResult=mvc.perform(post("/api/study-plans/generate").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"weekStart":"2026-12-14"}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.versionNumber").value(4)).andReturn();
        String fourthPlanJson=fourthPlanResult.getResponse().getContentAsString();
        assertThat(fourthPlanJson).contains(secondReviewId);
        String fourthPlanId=fourthPlanJson.substring(fourthPlanJson.indexOf("id")+5,fourthPlanJson.indexOf(",")-1);
        mvc.perform(post("/api/study-plans/"+fourthPlanId+"/approve").with(csrf()).session(session))
                .andExpect(status().isOk());
        MvcResult reviewActivities=mvc.perform(post("/api/study-plans/"+fourthPlanId+"/activities").with(csrf()).session(session))
                .andExpect(status().isOk()).andReturn();
        assertThat(reviewActivities.getResponse().getContentAsString()).contains(secondReviewId);
        MvcResult repeatedActivities=mvc.perform(post("/api/study-plans/"+fourthPlanId+"/activities").with(csrf()).session(session))
                .andExpect(status().isOk()).andReturn();
        assertThat(repeatedActivities.getResponse().getContentAsString()).contains(secondReviewId);
        MvcResult fifthPlanResult=mvc.perform(post("/api/study-plans/generate").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"weekStart":"2026-12-14"}
                        """)).andExpect(status().isCreated()).andReturn();
        assertThat(fifthPlanResult.getResponse().getContentAsString()).doesNotContain(secondReviewId);
        String fifthPlanJson = fifthPlanResult.getResponse().getContentAsString();
        String fifthPlanId = fifthPlanJson.substring(fifthPlanJson.indexOf("\"id\":\"") + 6,
                fifthPlanJson.indexOf("\"", fifthPlanJson.indexOf("\"id\":\"") + 6));
        String fifthItemId = fifthPlanJson.substring(fifthPlanJson.indexOf("\"id\":\"", fifthPlanJson.indexOf("\"items\"")) + 6,
                fifthPlanJson.indexOf("\"", fifthPlanJson.indexOf("\"id\":\"", fifthPlanJson.indexOf("\"items\"")) + 6));
        mvc.perform(delete("/api/study-plans/"+fifthPlanId+"/items/"+fifthItemId).with(csrf()).session(session))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/study-plans/"+fifthPlanId).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1));


        mvc.perform(put("/api/study-goals/"+studyGoalId).with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contestId":"%s","contentId":"%s","title":"Carga semanal concluída","type":"TIME",
                         "periodType":"WEEKLY","startDate":"2026-12-14","endDate":"2026-12-20",
                         "targetValue":600,"unit":"MINUTES","status":"COMPLETED"}
                        """.formatted(contestId,child))).andExpect(status().isOk());
        mvc.perform(post("/api/study-goals/"+studyGoalId+"/progress").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"measuredValue":30}
                        """)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/logout").with(csrf()).session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/library/categories")).andExpect(status().isUnauthorized());
    }
}
