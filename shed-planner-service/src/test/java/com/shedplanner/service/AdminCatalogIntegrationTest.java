package com.shedplanner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.service.security.AuthClient;
import com.shedplanner.service.security.AuthenticatedUser;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminCatalogIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;

  @MockitoBean private AuthClient authClient;

  @Test
  void seededCatalogIsEditableByAdminAndUsedInNewProjectPlans() throws Exception {
    when(authClient.validateBearerToken("admin-token"))
        .thenReturn(Optional.of(new AuthenticatedUser("admin-id", "admin")));
    when(authClient.validateBearerToken("user-token"))
        .thenReturn(Optional.of(new AuthenticatedUser("user-id", "alice")));

    mockMvc
        .perform(get("/api/admin/suppliers").header(HttpHeaders.AUTHORIZATION, "Bearer user-token"))
        .andExpect(status().isForbidden());

    MvcResult supplierCreated =
        mockMvc
            .perform(
                post("/api/admin/suppliers")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer admin-token")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"name":"North Timber Merchants","category":"BUILDING_MATERIAL","website":"https://northtimber.example","notes":"Regional promo"}
                        """))
            .andExpect(status().isCreated())
            .andReturn();
    String supplierId =
        objectMapper
            .readTree(supplierCreated.getResponse().getContentAsString())
            .get("id")
            .asText();

    MvcResult materialsRes =
        mockMvc
            .perform(
                get("/api/admin/materials").header(HttpHeaders.AUTHORIZATION, "Bearer admin-token"))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode materials = objectMapper.readTree(materialsRes.getResponse().getContentAsString());
    String osbId = null;
    for (JsonNode node : materials) {
      if ("osb3_18mm".equals(node.get("materialKey").asText())) {
        osbId = node.get("id").asText();
        break;
      }
    }
    assertThat(osbId).isNotBlank();

    mockMvc
        .perform(
            put("/api/admin/materials/" + osbId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "materialKey": "osb3_18mm",
                      "displayName": "18mm OSB3 Structural Sheet (2440x1220mm)",
                      "category": "BUILDING_MATERIAL",
                      "unit": "sheets",
                      "unitCost": 35.00,
                      "supplierId": "%s"
                    }
                    """
                        .formatted(supplierId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.supplierName").value("North Timber Merchants"));

    MvcResult projectRes =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer user-token")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "name": "Screwed Base Shed",
                          "description": "3m by 4m garden shed on ground screws",
                          "parameters": [
                            {"key": "width", "value": "3.0", "unit": "m"},
                            {"key": "length", "value": "4.0", "unit": "m"},
                            {"key": "base_material", "value": "Ground Screws", "unit": ""},
                            {"key": "roof_type", "value": "Pent Roof", "unit": ""},
                            {"key": "cladding", "value": "Feather Board", "unit": ""},
                            {"key": "roofing_material", "value": "EPDM", "unit": ""}
                          ]
                        }
                        """))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode project = objectMapper.readTree(projectRes.getResponse().getContentAsString());
    boolean matchedOsbSupplier = false;
    for (JsonNode item : project.get("materials")) {
      if (item.get("name").asText().startsWith("18mm OSB3")) {
        matchedOsbSupplier =
            "North Timber Merchants".equals(item.get("suggestedSupplier").asText());
      }
    }
    assertThat(matchedOsbSupplier).isTrue();
    assertThat(project.get("stages")).hasSize(5);
  }
}
