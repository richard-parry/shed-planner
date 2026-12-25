package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.GeminiProperties;
import com.shedplanner.planner.domain.MaterialItem;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.MaterialPriceComparisonDto;
import com.shedplanner.planner.dto.PriceCitationDto;
import com.shedplanner.planner.service.PriceCheckPromptSupport.GroundedPriceCheckResult;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GeminiPriceCheckServiceTest {

  private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";

  private MockRestServiceServer mockServer;
  private GeminiPriceCheckService service;
  private ShedProject project;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
    mockServer = MockRestServiceServer.bindTo(builder).build();
    GeminiProperties properties =
        new GeminiProperties(
            BASE_URL,
            "gemini-nano-banana-2.1",
            "gemini-helium",
            "2026-05-20",
            "encryption-secret",
            5,
            10);
    ObjectMapper objectMapper = new ObjectMapper();
    GeminiInteractionsClient interactionsClient =
        new GeminiInteractionsClient(builder.build(), properties, objectMapper);
    service = new GeminiPriceCheckService(interactionsClient, properties, objectMapper);

    Instant now = Instant.parse("2026-01-15T10:00:00Z");
    project = new ShedProject("u1", "Garden Shed", "3x2 timber shed", now, now);
    project.addMaterial(
        new MaterialItem(
            "C24 Treated Timber",
            new BigDecimal("10"),
            "lengths",
            new BigDecimal("100.00"),
            "TimberCraft"));
    project.addMaterial(
        new MaterialItem(
            "18mm OSB3 Sheet",
            new BigDecimal("4"),
            "sheets",
            new BigDecimal("120.00"),
            "BuildMart"));
  }

  @Test
  void sendsGroundedStructuredRequestAndParsesPricesCitationsAndQueries() {
    String responseJson =
        """
        {
          "steps": [
            {
              "type": "google_search_call",
              "arguments": {
                "queries": ["Wickes C24 timber price UK", "OSB3 18mm sheet UK price"]
              }
            },
            {
              "type": "model_output",
              "content": [
                {
                  "type": "text",
                  "text": "```json\\n{\\"summary\\":\\"Overall slightly higher than static.\\",\\"items\\":[{\\"materialName\\":\\"C24 Treated Timber\\",\\"liveUnitPriceGbp\\":11.5,\\"liveTotalCostGbp\\":115.0,\\"supplierName\\":\\"Wickes\\",\\"sourceUrl\\":\\"https://www.wickes.co.uk/c24\\",\\"notes\\":\\"2.4m inc VAT\\"},{\\"materialName\\":\\"Other Label\\",\\"liveUnitPriceGbp\\":27.5,\\"liveTotalCostGbp\\":0,\\"supplierName\\":\\"B&Q\\",\\"sourceUrl\\":\\"javascript:alert(1)\\",\\"notes\\":\\"Positional match\\"}]}\\n```",
                  "annotations": [
                    {
                      "type": "url_citation",
                      "title": "Wickes Timber",
                      "url": "https://www.wickes.co.uk/c24"
                    },
                    {
                      "type": "url_citation",
                      "title": "",
                      "url": "http://www.diy.com/osb3"
                    },
                    {
                      "type": "url_citation",
                      "title": "Bad",
                      "url": "data:text/html,<script>"
                    }
                  ]
                }
              ]
            }
          ]
        }
        """;

    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("x-goog-api-key", "user-api-key"))
        .andExpect(header("Api-Revision", "2026-05-20"))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.model").value("gemini-helium"))
        .andExpect(jsonPath("$.system_instruction").isString())
        .andExpect(jsonPath("$.tools[0].type").value("google_search"))
        .andExpect(jsonPath("$.response_format.type").value("text"))
        .andExpect(jsonPath("$.response_format.mime_type").value("application/json"))
        .andExpect(jsonPath("$.response_format.schema.type").value("object"))
        .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

    GroundedPriceCheckResult result =
        service.checkMaterialPrices("user-api-key", project, "South East UK");

    assertThat(result.modelName()).isEqualTo("gemini-helium");
    assertThat(result.summary()).isEqualTo("Overall slightly higher than static.");
    assertThat(result.staticTotalGbp()).isEqualByComparingTo("220.00");
    assertThat(result.liveTotalGbp()).isEqualByComparingTo("225.00");
    assertThat(result.differenceGbp()).isEqualByComparingTo("5.00");
    assertThat(result.searchQueries())
        .containsExactly("Wickes C24 timber price UK", "OSB3 18mm sheet UK price");
    assertThat(result.sources())
        .extracting(PriceCitationDto::title, PriceCitationDto::url)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("Wickes Timber", "https://www.wickes.co.uk/c24"),
            org.assertj.core.groups.Tuple.tuple("www.diy.com", "http://www.diy.com/osb3"));

    assertThat(result.items()).hasSize(2);
    MaterialPriceComparisonDto first = result.items().get(0);
    assertThat(first.liveUnitPrice()).isEqualByComparingTo("11.50");
    assertThat(first.liveTotalCost()).isEqualByComparingTo("115.00");
    assertThat(first.differenceGbp()).isEqualByComparingTo("15.00");
    assertThat(first.liveSupplier()).isEqualTo("Wickes");
    assertThat(first.sourceUrl()).isEqualTo("https://www.wickes.co.uk/c24");

    MaterialPriceComparisonDto second = result.items().get(1);
    assertThat(second.materialName()).isEqualTo("18mm OSB3 Sheet");
    assertThat(second.liveUnitPrice()).isEqualByComparingTo("27.50");
    assertThat(second.liveTotalCost()).isEqualByComparingTo("110.00");
    assertThat(second.differenceGbp()).isEqualByComparingTo("-10.00");
    assertThat(second.sourceUrl()).isEmpty();
    mockServer.verify();
  }

  @Test
  void fallsBackToStaticEstimatesWhenItemsMissingOrInvalid() {
    String responseJson =
        """
        {
          "steps": [
            {
              "type": "model_output",
              "content": [
                {
                  "type": "text",
                  "text": "{\\"summary\\":\\"\\",\\"items\\":[{\\"materialName\\":\\"C24 Treated Timber\\",\\"liveUnitPriceGbp\\":-1,\\"liveTotalCostGbp\\":null,\\"supplierName\\":\\"\\",\\"sourceUrl\\":\\"https://example.com/item\\",\\"notes\\":\\"\\"}]}"
                }
              ]
            }
          ]
        }
        """;

    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

    GroundedPriceCheckResult result = service.checkMaterialPrices("k", project, "UK");

    assertThat(result.summary()).isEqualTo("Live UK material price check completed.");
    assertThat(result.staticTotalGbp()).isEqualByComparingTo("220.00");
    assertThat(result.liveTotalGbp()).isEqualByComparingTo("220.00");
    assertThat(result.differenceGbp()).isEqualByComparingTo("0.00");
    assertThat(result.items().get(0).liveSupplier()).isEqualTo("TimberCraft");
    assertThat(result.items().get(0).notes()).contains("static estimate retained");
    assertThat(result.items().get(1).liveUnitPrice()).isEqualByComparingTo("30.00");
    assertThat(result.items().get(1).notes()).contains("static estimate retained");
    assertThat(result.sources())
        .extracting(PriceCitationDto::url)
        .containsExactly("https://example.com/item");
  }

  @Test
  void rejectsMissingStepsEmptyBodyAndBadJson() {
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withSuccess("", MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> service.checkMaterialPrices("k", project, "UK"))
        .isInstanceOf(GeminiIntegrationException.class);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> service.checkMaterialPrices("k", project, "UK"))
        .isInstanceOf(GeminiIntegrationException.class);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withSuccess(
                "{\"steps\":[{\"type\":\"model_output\",\"content\":[]}]}",
                MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> service.checkMaterialPrices("k", project, "UK"))
        .isInstanceOf(GeminiIntegrationException.class);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withSuccess("not-json", MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> service.checkMaterialPrices("k", project, "UK"))
        .isInstanceOf(GeminiIntegrationException.class);
  }

  @Test
  void mapsUnauthorizedForbiddenRateLimitAndServerErrors() {
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
    assertThatThrownBy(() -> service.checkMaterialPrices("bad", project, "UK"))
        .isInstanceOf(GeminiInvalidKeyException.class);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withStatus(HttpStatus.FORBIDDEN)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"message\":\"Key disabled\"}}"));
    assertThatThrownBy(() -> service.checkMaterialPrices("bad", project, "UK"))
        .isInstanceOf(GeminiInvalidKeyException.class)
        .hasMessageContaining("Key disabled");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Quota reached\"}"));
    assertThatThrownBy(() -> service.checkMaterialPrices("k", project, "UK"))
        .isInstanceOf(GeminiRateLimitException.class)
        .hasMessageContaining("Quota reached");

    mockServer.reset();
    mockServer.expect(requestTo(BASE_URL + "/interactions")).andRespond(withServerError());
    assertThatThrownBy(() -> service.checkMaterialPrices("k", project, "UK"))
        .isInstanceOf(GeminiIntegrationException.class);

    mockServer.reset();
    mockServer.expect(requestTo(BASE_URL + "/interactions")).andRespond(withResourceNotFound());
    assertThatThrownBy(() -> service.checkMaterialPrices("k", project, "UK"))
        .isInstanceOf(GeminiIntegrationException.class);
  }
}
