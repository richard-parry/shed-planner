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
import com.shedplanner.jsf.dto.SaveSupplierRequest;
import com.shedplanner.jsf.dto.SupplierDto;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdminCatalogBeanTest {

  private static final UUID SUPPLIER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

  private AdminCatalogClient client;
  private UserSessionBean session;
  private FacesNotifier notifier;
  private AdminCatalogBean bean;

  @BeforeEach
  void setUp() {
    client = mock(AdminCatalogClient.class);
    session = new UserSessionBean("admin");
    notifier = mock(FacesNotifier.class);
    bean = new AdminCatalogBean(client, session, notifier);
  }

  @Test
  void initGuardsAccessAndLoadsSuppliersForAdmin() {
    assertThat(bean.init()).isEqualTo("/login.xhtml?faces-redirect=true");

    session.login(new AuthResponse("u-tok", "u1", "alice"));
    assertThat(bean.init()).isEqualTo("/projects.xhtml?faces-redirect=true");
    assertThat(bean.saveSupplier()).isEqualTo("/projects.xhtml?faces-redirect=true");
    assertThat(bean.deleteSupplier(SUPPLIER_ID)).isEqualTo("/projects.xhtml?faces-redirect=true");

    session.login(new AuthResponse("a-tok", "a1", "admin"));
    SupplierDto supplier =
        new SupplierDto(SUPPLIER_ID, "Jewson", "BUILDING_MATERIAL", "https://jewson.co.uk", "UK");
    when(client.listSuppliers("a-tok")).thenReturn(List.of(supplier));

    assertThat(bean.init()).isNull();
    assertThat(bean.getCategoryOptions()).containsExactly("BUILDING_MATERIAL", "CONSUMABLE");
    assertThat(bean.getSuppliers()).containsExactly(supplier);
  }

  @Test
  void managesSupplierCreateEditDeleteAndErrors() {
    session.login(new AuthResponse("a-tok", "a1", "admin"));
    when(client.listSuppliers("a-tok")).thenReturn(List.of());

    bean.setSupplierName("Screwfix");
    bean.setSupplierCategory("CONSUMABLE");
    bean.setSupplierWebsite("https://screwfix.com");
    bean.setSupplierNotes("Fixings");
    assertThat(bean.saveSupplier()).isNull();
    verify(client).createSupplier(eq("a-tok"), any(SaveSupplierRequest.class));
    verify(notifier).addInfo("Supplier added");

    SupplierDto supplier =
        new SupplierDto(SUPPLIER_ID, "Screwfix", "CONSUMABLE", "https://screwfix.com", "Fixings");
    bean.editSupplier(supplier);
    assertThat(bean.getEditingSupplierId()).isEqualTo(SUPPLIER_ID.toString());
    assertThat(bean.saveSupplier()).isNull();
    verify(client).updateSupplier(eq("a-tok"), eq(SUPPLIER_ID), any(SaveSupplierRequest.class));
    verify(notifier).addInfo("Supplier updated");

    assertThat(bean.deleteSupplier(SUPPLIER_ID)).isNull();
    verify(client).deleteSupplier("a-tok", SUPPLIER_ID);
    verify(notifier).addInfo("Supplier deleted");

    when(client.listSuppliers("a-tok"))
        .thenThrow(new RemoteServiceException(503, "Unavailable", null));
    bean.init();
    verify(notifier).addError("Unavailable");
  }
}
