package com.example.crudreference.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * <b>End-to-end integration test</b>: {@code @SpringBootTest} starts the whole application (controllers,
 * services, repositories, Flyway, H2) and {@code @AutoConfigureMockMvc} sends requests through it. Unlike
 * the slice tests nothing is mocked, so this proves the layers work together: real SQL, real transactions,
 * real {@code @Version} increments and real auditing.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CrudApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;

    private JsonNode body(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsString());
    }

    @Test
    void fullProductLifecycle() throws Exception {
        // create a category
        MvcResult cat = mvc.perform(post("/api/v1/categories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Integration Garden\",\"description\":\"it\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long categoryId = body(cat).get("id").asLong();

        // create a product -> 201 + Location + ETag "0"
        MvcResult created = mvc.perform(post("/api/v1/products").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku":"GAR-7001","name":"Rake","price":15.00,"stock":4,"categoryId":%d}
                                """.formatted(categoryId)))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();
        String location = created.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(location).matches("http://localhost/api/v1/products/\\d+");
        String path = location.replace("http://localhost", "");

        // conditional GET -> 304
        mvc.perform(get(path).header(HttpHeaders.IF_NONE_MATCH, "\"0\"")).andExpect(status().isNotModified());

        // PATCH with correct If-Match -> version 1
        mvc.perform(patch(path).header(HttpHeaders.IF_MATCH, "\"0\"").contentType("application/merge-patch+json")
                        .content("{\"stock\": 2}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""))
                .andExpect(jsonPath("$.stock").value(2))
                .andExpect(jsonPath("$.name").value("Rake"));

        // PUT with the old ETag -> 412 (lost update prevented)
        String put = """
                {"sku":"GAR-7001","name":"Steel Rake","price":18.00,"stock":2,"status":"ACTIVE","categoryId":%d}
                """.formatted(categoryId);
        mvc.perform(put(path).header(HttpHeaders.IF_MATCH, "\"0\"").contentType(MediaType.APPLICATION_JSON).content(put))
                .andExpect(status().isPreconditionFailed());
        mvc.perform(put(path).header(HttpHeaders.IF_MATCH, "\"1\"").contentType(MediaType.APPLICATION_JSON).content(put))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Steel Rake"))
                .andExpect(jsonPath("$.version").value(2));

        // search, nested list, stats, low-stock
        mvc.perform(get("/api/v1/products").param("name", "rake").param("categoryId", String.valueOf(categoryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/v1/categories/{id}/products", categoryId)).andExpect(jsonPath("$.content[0].sku").value("GAR-7001"));
        mvc.perform(get("/api/v1/products/low-stock").param("threshold", "3"))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(1)));
        mvc.perform(get("/api/v1/categories/stats")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/products/sku/GAR-7001")).andExpect(status().isOk());

        // category still in use -> 409; delete product then category -> 204
        mvc.perform(delete("/api/v1/categories/{id}", categoryId)).andExpect(status().isConflict());
        mvc.perform(delete(path).header(HttpHeaders.IF_MATCH, "\"2\"")).andExpect(status().isNoContent());
        mvc.perform(get(path)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/categories/{id}", categoryId)).andExpect(status().isNoContent());
    }

    @Test
    void duplicatesAndBadReferences() throws Exception {
        mvc.perform(post("/api/v1/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"ELE-1001\",\"name\":\"Dup\",\"price\":1,\"stock\":1,\"categoryId\":1}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"ELE-7999\",\"name\":\"Orphan\",\"price\":1,\"stock\":1,\"categoryId\":99999}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/v1/categories").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"books\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void sortingByUnknownPropertyIsA400NotA500() throws Exception {
        mvc.perform(get("/api/v1/products").param("sort", "password"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:problem-type:invalid-sort"));
    }

    @Test
    void openApiAndHealthAreAvailable() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(jsonPath("$.info.title").exists());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void xmlListAndXmlProblemDetail() throws Exception {
        mvc.perform(get("/api/v1/categories").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, org.hamcrest.Matchers.startsWith("application/xml")));
        mvc.perform(get("/api/v1/categories/99999").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotFound());
    }
}
