package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.AdminCatalogClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.CatalogMaterialDto;
import com.shedplanner.jsf.dto.SaveCatalogMaterialRequest;
import com.shedplanner.jsf.dto.SupplierDto;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdminMaterialBeanTest {

  private static final UUID SUPPLIER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
  private static final UUID MATERIAL_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");

  private AdminCatalogClient client;
  private UserSessionBean session;
  private FacesNotifier notifier;
  private AdminMaterialBean bean;

  @BeforeEach
  void setUp() {
    client = mock(AdminCatalogClient.class);
    session = new UserSessionBean("admin");
    notifier = mock(FacesNotifier.class);
    bean = new AdminMaterialBean(client, session, notifier);
  }

  @Test
  void initGuardsAccessAndLoadsMaterialsForAdmin() {
    session.login(new AuthResponse("u-tok", "u1", "alice"));
    bean.init();
    assertThat(bean.getMaterials()).isEmpty();
    assertThat(bean.saveMaterial()).isEqualTo("/projects.xhtml?faces-redirect=true");
    assertThat(bean.deleteMaterial(MATERIAL_ID)).isEqualTo("/projects.xhtml?faces-redirect=true");

    session.login(new AuthResponse("a-tok", "a1", "admin"));
    SupplierDto supplier =
        new SupplierDto(SUPPLIER_ID, "Jewson", "BUILDING_MATERIAL", "https://jewson.co.uk", "UK");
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
    when(client.listSuppliers("a-tok")).thenReturn(List.of(supplier));
    when(client.listMaterials("a-tok")).thenReturn(List.of(material));

    bean.init();
    assertThat(bean.getSuppliers()).containsExactly(supplier);
    assertThat(bean.getMaterials()).containsExactly(material);
  }

  @Test
  void managesMaterialCreateEditDeleteAndErrors() {
    session.login(new AuthResponse("a-tok", "a1", "admin"));
    when(client.listSuppliers("a-tok")).thenReturn(List.of());
    when(client.listMaterials("a-tok")).thenReturn(List.of());

    bean.setMaterialKey("osb3_18mm");
    bean.setMaterialDisplayName("18mm OSB3");
    bean.setMaterialCategory("BUILDING_MATERIAL");
    bean.setMaterialUnit("sheets");
    bean.setMaterialUnitCost("28.50");
    bean.setMaterialSupplierId(SUPPLIER_ID.toString());
    assertThat(bean.saveMaterial()).isNull();
    verify(client).createMaterial(eq("a-tok"), any(SaveCatalogMaterialRequest.class));
    verify(notifier).addInfo("Catalog material added");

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
    bean.editMaterial(material);
    assertThat(bean.getEditingMaterialId()).isEqualTo(MATERIAL_ID.toString());
    assertThat(bean.saveMaterial()).isNull();
    verify(client)
        .updateMaterial(eq("a-tok"), eq(MATERIAL_ID), any(SaveCatalogMaterialRequest.class));
    verify(notifier).addInfo("Catalog material updated");

    assertThat(bean.deleteMaterial(MATERIAL_ID)).isNull();
    verify(client).deleteMaterial("a-tok", MATERIAL_ID);
    verify(notifier).addInfo("Catalog material deleted");

    when(client.listMaterials("a-tok"))
        .thenThrow(new RemoteServiceException(503, "Unavailable", null));
    bean.init();
    verify(notifier).addError("Unavailable");
  }
}
