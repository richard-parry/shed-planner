package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.AdminCatalogClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.SaveSupplierRequest;
import com.shedplanner.jsf.dto.SupplierDto;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("adminCatalogBean")
@RequestScope
@RequiredArgsConstructor
public class AdminCatalogBean {

  static final String DEFAULT_CATEGORY = "BUILDING_MATERIAL";
  static final String PROJECTS_REDIRECT = "/projects.xhtml?faces-redirect=true";
  private static final List<String> CATEGORY_OPTIONS = List.of(DEFAULT_CATEGORY, "CONSUMABLE");

  private final AdminCatalogClient adminCatalogClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;

  private List<SupplierDto> suppliers = List.of();

  @Getter @Setter private String editingSupplierId = "";
  @Getter @Setter private String supplierName = "";
  @Getter @Setter private String supplierCategory = DEFAULT_CATEGORY;
  @Getter @Setter private String supplierWebsite = "";
  @Getter @Setter private String supplierNotes = "";

  public List<String> getCategoryOptions() {
    return CATEGORY_OPTIONS;
  }

  public List<SupplierDto> getSuppliers() {
    return Collections.unmodifiableList(suppliers);
  }

  public String init() {
    if (!userSession.isLoggedIn()) {
      return "/login.xhtml?faces-redirect=true";
    }
    if (!userSession.isAdmin()) {
      notifier.addError("Administrator access required");
      return PROJECTS_REDIRECT;
    }
    loadSuppliers();
    return null;
  }

  public String saveSupplier() {
    if (!ensureAdmin()) {
      return PROJECTS_REDIRECT;
    }
    SaveSupplierRequest request =
        new SaveSupplierRequest(supplierName, supplierCategory, supplierWebsite, supplierNotes);
    try {
      if (editingSupplierId != null && !editingSupplierId.isBlank()) {
        UUID id = UUID.fromString(editingSupplierId.trim());
        adminCatalogClient.updateSupplier(userSession.getToken(), id, request);
        notifier.addInfo("Supplier updated");
      } else {
        adminCatalogClient.createSupplier(userSession.getToken(), request);
        notifier.addInfo("Supplier added");
      }
      cancelSupplierEdit();
    } catch (IllegalArgumentException | RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
    }
    loadSuppliers();
    return null;
  }

  public void editSupplier(SupplierDto supplier) {
    this.editingSupplierId = supplier.id().toString();
    this.supplierName = supplier.name();
    this.supplierCategory = supplier.category();
    this.supplierWebsite = supplier.website();
    this.supplierNotes = supplier.notes();
  }

  public void cancelSupplierEdit() {
    this.editingSupplierId = "";
    this.supplierName = "";
    this.supplierCategory = DEFAULT_CATEGORY;
    this.supplierWebsite = "";
    this.supplierNotes = "";
  }

  public String deleteSupplier(UUID id) {
    if (!ensureAdmin()) {
      return PROJECTS_REDIRECT;
    }
    try {
      adminCatalogClient.deleteSupplier(userSession.getToken(), id);
      notifier.addInfo("Supplier deleted");
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
    }
    loadSuppliers();
    return null;
  }

  private boolean ensureAdmin() {
    if (!userSession.isAdmin()) {
      notifier.addError("Administrator access required");
      return false;
    }
    return true;
  }

  private void loadSuppliers() {
    try {
      suppliers = adminCatalogClient.listSuppliers(userSession.getToken());
    } catch (RemoteServiceException ex) {
      suppliers = List.of();
      notifier.addError(ex.getMessage());
    }
  }
}
