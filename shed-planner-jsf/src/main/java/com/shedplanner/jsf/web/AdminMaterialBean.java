package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.AdminCatalogClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.CatalogMaterialDto;
import com.shedplanner.jsf.dto.SaveCatalogMaterialRequest;
import com.shedplanner.jsf.dto.SupplierDto;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("adminMaterialBean")
@RequestScope
@RequiredArgsConstructor
public class AdminMaterialBean {

  private final AdminCatalogClient adminCatalogClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;

  private List<CatalogMaterialDto> materials = List.of();
  private List<SupplierDto> suppliers = List.of();

  @Getter @Setter private String editingMaterialId = "";
  @Getter @Setter private String materialKey = "";
  @Getter @Setter private String materialDisplayName = "";
  @Getter @Setter private String materialCategory = AdminCatalogBean.DEFAULT_CATEGORY;
  @Getter @Setter private String materialUnit = "";
  @Getter @Setter private String materialUnitCost = "";
  @Getter @Setter private String materialSupplierId = "";

  public List<CatalogMaterialDto> getMaterials() {
    return Collections.unmodifiableList(materials);
  }

  public List<SupplierDto> getSuppliers() {
    return Collections.unmodifiableList(suppliers);
  }

  public void init() {
    if (userSession.isAdmin()) {
      loadCatalog();
    }
  }

  public String saveMaterial() {
    if (!ensureAdmin()) {
      return AdminCatalogBean.PROJECTS_REDIRECT;
    }
    try {
      BigDecimal unitCost = new BigDecimal(materialUnitCost.trim());
      UUID supplierId = UUID.fromString(materialSupplierId.trim());
      SaveCatalogMaterialRequest request =
          new SaveCatalogMaterialRequest(
              materialKey,
              materialDisplayName,
              materialCategory,
              materialUnit,
              unitCost,
              supplierId);
      if (editingMaterialId != null && !editingMaterialId.isBlank()) {
        UUID id = UUID.fromString(editingMaterialId.trim());
        adminCatalogClient.updateMaterial(userSession.getToken(), id, request);
        notifier.addInfo("Catalog material updated");
      } else {
        adminCatalogClient.createMaterial(userSession.getToken(), request);
        notifier.addInfo("Catalog material added");
      }
      cancelMaterialEdit();
    } catch (RuntimeException ex) {
      notifier.addError(ex.getMessage());
    }
    loadCatalog();
    return null;
  }

  public void editMaterial(CatalogMaterialDto material) {
    this.editingMaterialId = material.id().toString();
    this.materialKey = material.materialKey();
    this.materialDisplayName = material.displayName();
    this.materialCategory = material.category();
    this.materialUnit = material.unit();
    this.materialUnitCost = material.unitCost().toPlainString();
    this.materialSupplierId = material.supplierId().toString();
  }

  public void cancelMaterialEdit() {
    this.editingMaterialId = "";
    this.materialKey = "";
    this.materialDisplayName = "";
    this.materialCategory = AdminCatalogBean.DEFAULT_CATEGORY;
    this.materialUnit = "";
    this.materialUnitCost = "";
    this.materialSupplierId = "";
  }

  public String deleteMaterial(UUID id) {
    if (!ensureAdmin()) {
      return AdminCatalogBean.PROJECTS_REDIRECT;
    }
    try {
      adminCatalogClient.deleteMaterial(userSession.getToken(), id);
      notifier.addInfo("Catalog material deleted");
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
    }
    loadCatalog();
    return null;
  }

  private boolean ensureAdmin() {
    if (!userSession.isAdmin()) {
      notifier.addError("Administrator access required");
      return false;
    }
    return true;
  }

  private void loadCatalog() {
    try {
      suppliers = adminCatalogClient.listSuppliers(userSession.getToken());
      materials = adminCatalogClient.listMaterials(userSession.getToken());
    } catch (RemoteServiceException ex) {
      suppliers = List.of();
      materials = List.of();
      notifier.addError(ex.getMessage());
    }
  }
}
