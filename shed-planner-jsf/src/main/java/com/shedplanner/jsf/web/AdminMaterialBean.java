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

  /**
   * Returns an unmodifiable view of the catalog materials loaded for the admin materials view.
   *
   * <p>Used by JSF tables to render material definitions while preventing external mutation of bean
   * state. Internally wraps {@code materials} with {@link Collections#unmodifiableList(List)}.
   *
   * @return unmodifiable list of {@link CatalogMaterialDto} entries
   */
  public List<CatalogMaterialDto> getMaterials() {
    return Collections.unmodifiableList(materials);
  }

  /**
   * Returns an unmodifiable view of available suppliers for material assignment dropdowns.
   *
   * <p>Used by the material edit form to select a supplier for a material. Internally wraps {@code
   * suppliers} with {@link Collections#unmodifiableList(List)}.
   *
   * @return unmodifiable list of {@link SupplierDto} entries
   */
  public List<SupplierDto> getSuppliers() {
    return Collections.unmodifiableList(suppliers);
  }

  /**
   * Loads catalog materials and suppliers when the view initializes for an administrator.
   *
   * <p>Used alongside {@code adminCatalogBean} on the admin catalog page. Checks {@code
   * userSession.isAdmin()} and invokes {@link #loadCatalog()} only when authorized.
   */
  public void init() {
    if (userSession.isAdmin()) {
      loadCatalog();
    }
  }

  /**
   * Creates or updates a catalog material from the current form inputs.
   *
   * <p>Bound to the save action on the admin material form. Verifies admin access via {@link
   * #ensureAdmin()}, parses {@code materialUnitCost} as a {@link BigDecimal} and {@code
   * materialSupplierId} as a {@link UUID}, constructs a {@link SaveCatalogMaterialRequest}, and
   * calls either {@code updateMaterial} (when {@code editingMaterialId} is non-blank) or {@code
   * createMaterial} on {@code adminCatalogClient}. Resets the form and emits a Faces info message
   * on success, reports any {@link RuntimeException} via {@code notifier}, and reloads the catalog.
   *
   * @return {@code AdminCatalogBean.PROJECTS_REDIRECT} if the user lacks admin access, or {@code
   *     null} to remain on the page
   */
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

  /**
   * Populates the material form fields from an existing material record for editing.
   *
   * <p>Triggered when an administrator selects a material row to edit. Copies the material's ID,
   * key, display name, category, unit, plain-string unit cost, and supplier ID into the
   * corresponding form properties.
   *
   * @param material the catalog material selected for editing
   */
  public void editMaterial(CatalogMaterialDto material) {
    this.editingMaterialId = material.id().toString();
    this.materialKey = material.materialKey();
    this.materialDisplayName = material.displayName();
    this.materialCategory = material.category();
    this.materialUnit = material.unit();
    this.materialUnitCost = material.unitCost().toPlainString();
    this.materialSupplierId = material.supplierId().toString();
  }

  /**
   * Resets all material form fields back to empty defaults and exits edit mode.
   *
   * <p>Used when cancelling a material edit or after a material is successfully saved. Clears
   * {@code editingMaterialId}, {@code materialKey}, {@code materialDisplayName}, {@code
   * materialUnit}, {@code materialUnitCost}, and {@code materialSupplierId}, and resets {@code
   * materialCategory} to {@code AdminCatalogBean.DEFAULT_CATEGORY}.
   */
  public void cancelMaterialEdit() {
    this.editingMaterialId = "";
    this.materialKey = "";
    this.materialDisplayName = "";
    this.materialCategory = AdminCatalogBean.DEFAULT_CATEGORY;
    this.materialUnit = "";
    this.materialUnitCost = "";
    this.materialSupplierId = "";
  }

  /**
   * Deletes a catalog material by ID and refreshes the catalog lists.
   *
   * <p>Invoked from the delete button on a material row. Checks {@link #ensureAdmin()}, sends the
   * delete request through {@code adminCatalogClient.deleteMaterial}, displays either a
   * confirmation or {@link RemoteServiceException} message via {@code notifier}, and calls {@link
   * #loadCatalog()}.
   *
   * @param id unique identifier of the material to delete
   * @return {@code AdminCatalogBean.PROJECTS_REDIRECT} if unauthorized, or {@code null} to stay on
   *     the view
   */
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

  /**
   * Verifies that the active session belongs to an administrator and records an error if not.
   *
   * <p>Guards mutating material operations before calling remote services. Evaluates {@code
   * userSession.isAdmin()} and adds {@code "Administrator access required"} to {@code notifier}
   * when false.
   *
   * @return {@code true} if the current user is an administrator, {@code false} otherwise
   */
  private boolean ensureAdmin() {
    if (!userSession.isAdmin()) {
      notifier.addError("Administrator access required");
      return false;
    }
    return true;
  }

  /**
   * Loads both suppliers and catalog materials from the remote catalog service.
   *
   * <p>Called on view initialization and after material mutations so dropdowns and tables stay
   * synchronized. Fetches suppliers and materials with the session token; on {@link
   * RemoteServiceException}, resets both lists to empty and reports the failure via {@code
   * notifier}.
   */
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
