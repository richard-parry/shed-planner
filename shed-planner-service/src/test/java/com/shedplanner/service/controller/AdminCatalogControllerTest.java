package com.shedplanner.service.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shedplanner.service.config.SecurityConfig;
import com.shedplanner.service.dto.CatalogMaterialDto;
import com.shedplanner.service.dto.SupplierDto;
import com.shedplanner.service.security.AuthClient;
import com.shedplanner.service.security.AuthTokenFilter;
import com.shedplanner.service.security.AuthenticatedUser;
import com.shedplanner.service.service.CatalogConflictException;
import com.shedplanner.service.service.CatalogNotFoundException;
import com.shedplanner.service.service.CatalogService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {AdminCatalogController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, AuthTokenFilter.class})
class AdminCatalogControllerTest {

  private static final UUID SUPPLIER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
  private static final UUID MATERIAL_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");

  @Autowired private MockMvc mockMvc;
  @MockitoBean private AuthClient authClient;
  @MockitoBean private CatalogService catalogService;

  @BeforeEach
  void setUp() {
    when(authClient.validateBearerToken("user-tok"))
        .thenReturn(Optional.of(new AuthenticatedUser("u1", "alice")));
    when(authClient.validateBearerToken("admin-tok"))
        .thenReturn(Optional.of(new AuthenticatedUser("a1", "admin")));
  }

  @Test
  void enforcesAdminRoleOnCatalogEndpoints() throws Exception {
    mockMvc.perform(get("/api/admin/suppliers")).andExpect(status().isUnauthorized());

    mockMvc
        .perform(get("/api/admin/suppliers").header(HttpHeaders.AUTHORIZATION, "Bearer user-tok"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("FORBIDDEN"));
  }

  @Test
  void performsSupplierAndMaterialCrudAndMapsErrors() throws Exception {
    SupplierDto supplier =
        new SupplierDto(SUPPLIER_ID, "Jewson", "BUILDING_MATERIAL", "https://jewson.co.uk", "");
    CatalogMaterialDto material =
        new CatalogMaterialDto(
            MATERIAL_ID,
            "osb3_18mm",
            "18mm OSB3",
            "BUILDING_MATERIAL",
            "sheets",
            new BigDecimal("28.50"),
            SUPPLIER_ID,
            "Jewson");

    when(catalogService.listSuppliers()).thenReturn(List.of(supplier));
    when(catalogService.createSupplier(any())).thenReturn(supplier);
    when(catalogService.updateSupplier(eq(SUPPLIER_ID), any())).thenReturn(supplier);
    doNothing().when(catalogService).deleteSupplier(SUPPLIER_ID);

    when(catalogService.listMaterials()).thenReturn(List.of(material));
    when(catalogService.createMaterial(any())).thenReturn(material);
    when(catalogService.updateMaterial(eq(MATERIAL_ID), any())).thenReturn(material);
    doNothing().when(catalogService).deleteMaterial(MATERIAL_ID);

    mockMvc
        .perform(get("/api/admin/suppliers").header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].name").value("Jewson"));

    mockMvc
        .perform(
            post("/api/admin/suppliers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"name":"Jewson","category":"BUILDING_MATERIAL","website":"https://jewson.co.uk","notes":""}
                    """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(SUPPLIER_ID.toString()));

    mockMvc
        .perform(
            put("/api/admin/suppliers/" + SUPPLIER_ID)
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"name":"Jewson","category":"BUILDING_MATERIAL","website":"","notes":""}
                    """))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            delete("/api/admin/suppliers/" + SUPPLIER_ID)
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok"))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(get("/api/admin/materials").header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].materialKey").value("osb3_18mm"));

    mockMvc
        .perform(
            post("/api/admin/materials")
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"materialKey":"osb3_18mm","displayName":"18mm OSB3","category":"BUILDING_MATERIAL","unit":"sheets","unitCost":28.50,"supplierId":"33333333-3333-3333-3333-333333333333"}
                    """))
        .andExpect(status().isCreated());

    mockMvc
        .perform(
            put("/api/admin/materials/" + MATERIAL_ID)
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"materialKey":"osb3_18mm","displayName":"18mm OSB3","category":"BUILDING_MATERIAL","unit":"sheets","unitCost":28.50,"supplierId":"33333333-3333-3333-3333-333333333333"}
                    """))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            delete("/api/admin/materials/" + MATERIAL_ID)
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok"))
        .andExpect(status().isNoContent());

    doThrow(new CatalogConflictException("Duplicate")).when(catalogService).createSupplier(any());
    mockMvc
        .perform(
            post("/api/admin/suppliers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"name":"Jewson","category":"BUILDING_MATERIAL","website":"","notes":""}
                    """))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("CONFLICT"));

    doThrow(new CatalogNotFoundException("Missing"))
        .when(catalogService)
        .deleteMaterial(MATERIAL_ID);
    mockMvc
        .perform(
            delete("/api/admin/materials/" + MATERIAL_ID)
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("NOT_FOUND"));

    doThrow(new IllegalArgumentException("Bad category"))
        .when(catalogService)
        .createMaterial(any());
    mockMvc
        .perform(
            post("/api/admin/materials")
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"materialKey":"bad","displayName":"Bad","category":"NOPE","unit":"m","unitCost":1.00,"supplierId":"33333333-3333-3333-3333-333333333333"}
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
  }
}
