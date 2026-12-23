package com.shedplanner.jsf.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.shedplanner.jsf.dto.CatalogMaterialDto;
import com.shedplanner.jsf.dto.SaveCatalogMaterialRequest;
import com.shedplanner.jsf.dto.SaveSupplierRequest;
import com.shedplanner.jsf.dto.SupplierDto;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class AdminCatalogClientTest {

  private static final UUID SUPPLIER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
  private static final UUID MATERIAL_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");

  @Test
  void managesAdminSuppliersAndMaterials() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://planner.local");
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    AdminCatalogClient client = new AdminCatalogClient(builder.build());

    String supplierJson =
        """
        {"id":"33333333-3333-3333-3333-333333333333","name":"Jewson","category":"BUILDING_MATERIAL","website":"","notes":""}
        """;
    String materialJson =
        """
        {"id":"44444444-4444-4444-4444-444444444444","materialKey":"osb3_18mm","displayName":"18mm OSB3","category":"BUILDING_MATERIAL","unit":"sheets","unitCost":28.50,"supplierId":"33333333-3333-3333-3333-333333333333","supplierName":"Jewson"}
        """;

    server
        .expect(requestTo("http://planner.local/api/admin/suppliers"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("[" + supplierJson + "]", MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://planner.local/api/admin/suppliers"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withSuccess(supplierJson, MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://planner.local/api/admin/suppliers/" + SUPPLIER_ID))
        .andExpect(method(HttpMethod.PUT))
        .andRespond(withSuccess(supplierJson, MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://planner.local/api/admin/suppliers/" + SUPPLIER_ID))
        .andExpect(method(HttpMethod.DELETE))
        .andRespond(withNoContent());

    server
        .expect(requestTo("http://planner.local/api/admin/materials"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("[" + materialJson + "]", MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://planner.local/api/admin/materials"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withSuccess(materialJson, MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://planner.local/api/admin/materials/" + MATERIAL_ID))
        .andExpect(method(HttpMethod.PUT))
        .andRespond(withSuccess(materialJson, MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://planner.local/api/admin/materials/" + MATERIAL_ID))
        .andExpect(method(HttpMethod.DELETE))
        .andRespond(withNoContent());

    SaveSupplierRequest supReq = new SaveSupplierRequest("Jewson", "BUILDING_MATERIAL", "", "");
    SaveCatalogMaterialRequest matReq =
        new SaveCatalogMaterialRequest(
            "osb3_18mm",
            "18mm OSB3",
            "BUILDING_MATERIAL",
            "sheets",
            new BigDecimal("28.50"),
            SUPPLIER_ID);

    List<SupplierDto> suppliers = client.listSuppliers("a-tok");
    assertThat(suppliers).hasSize(1);
    assertThat(client.createSupplier("a-tok", supReq).name()).isEqualTo("Jewson");
    assertThat(client.updateSupplier("a-tok", SUPPLIER_ID, supReq).id()).isEqualTo(SUPPLIER_ID);
    client.deleteSupplier("a-tok", SUPPLIER_ID);

    List<CatalogMaterialDto> materials = client.listMaterials("a-tok");
    assertThat(materials).hasSize(1);
    assertThat(client.createMaterial("a-tok", matReq).materialKey()).isEqualTo("osb3_18mm");
    assertThat(client.updateMaterial("a-tok", MATERIAL_ID, matReq).id()).isEqualTo(MATERIAL_ID);
    client.deleteMaterial("a-tok", MATERIAL_ID);
    server.verify();
  }

  @Test
  void extractsErrorMessagesAndWrapsTransportFailures() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://planner.local");
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    AdminCatalogClient client = new AdminCatalogClient(builder.build());

    server
        .expect(requestTo("http://planner.local/api/admin/suppliers"))
        .andRespond(
            withBadRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"CONFLICT\",\"message\":\"Supplier already exists\"}"));
    server
        .expect(requestTo("http://planner.local/api/admin/materials"))
        .andRespond(withBadRequest().body(""));
    server
        .expect(requestTo("http://planner.local/api/admin/suppliers"))
        .andRespond(
            req -> {
              throw new ResourceAccessException("down");
            });

    SaveSupplierRequest supReq = new SaveSupplierRequest("Jewson", "BUILDING_MATERIAL", "", "");
    assertThatThrownBy(() -> client.createSupplier("a-tok", supReq))
        .isInstanceOf(RemoteServiceException.class)
        .hasMessage("Supplier already exists");
    assertThatThrownBy(() -> client.listMaterials("a-tok"))
        .isInstanceOf(RemoteServiceException.class)
        .hasMessage("Unable to load catalog materials");
    assertThatThrownBy(() -> client.listSuppliers("a-tok"))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(503));
    server.verify();
  }
}
