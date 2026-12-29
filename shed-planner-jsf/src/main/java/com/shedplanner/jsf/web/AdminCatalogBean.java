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

  /**
   * Returns an unmodifiable view of the suppliers loaded for the admin catalog page.
   *
   * <p>Used by JSF data tables to render the current supplier list without allowing template code
   * to mutate bean state. Internally wraps the backing {@code suppliers} list with {@link
   * Collections#unmodifiableList(List)}.
   *
   * @return unmodifiable list of {@link SupplierDto} records
   */
  public List<SupplierDto> getSuppliers() {
    return Collections.unmodifiableList(suppliers);
  }

  /**
   * Initializes the admin supplier catalog view and enforces authentication and admin role access.
   *
   * <p>Invoked as a JSF view action before rendering the supplier management page. Checks {@code
   * userSession.isLoggedIn()} (redirecting to {@code /login.xhtml} if unauthenticated) and {@code
   * userSession.isAdmin()} (adding an error notification and redirecting to {@code /projects.xhtml}
   * if unauthorized), then calls {@link #loadSuppliers()} to populate the table.
   *
   * @return redirect outcome for unauthenticated or non-admin users, or {@code null} to render the
   *     current view
   */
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

  /**
   * Creates a new supplier or updates an existing one from the current form fields.
   *
   * <p>Bound to the save action on the admin suppliers form. Verifies administrator access via
   * {@link #ensureAdmin()}, builds a {@link SaveSupplierRequest}, calls either {@code
   * updateSupplier} (when {@code editingSupplierId} is non-blank and parses as a {@link UUID}) or
   * {@code createSupplier} on {@code adminCatalogClient}, posts a Faces info message, and resets
   * the form on success; catches {@link IllegalArgumentException} or {@link RemoteServiceException}
   * to report errors, and always reloads suppliers before returning.
   *
   * @return {@code PROJECTS_REDIRECT} when the caller is not an administrator, or {@code null} to
   *     stay on the page
   */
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

  /**
   * Populates the supplier form fields with an existing supplier for editing.
   *
   * <p>Triggered when an administrator clicks edit on a row in the suppliers table. Copies the
   * supplier's {@code id} (converted to string), {@code name}, {@code category}, {@code website},
   * and {@code notes} into the request-scoped form fields so submitting saves an update.
   *
   * @param supplier the supplier record selected from the catalog table
   */
  public void editSupplier(SupplierDto supplier) {
    this.editingSupplierId = supplier.id().toString();
    this.supplierName = supplier.name();
    this.supplierCategory = supplier.category();
    this.supplierWebsite = supplier.website();
    this.supplierNotes = supplier.notes();
  }

  /**
   * Clears the supplier form fields and resets edit mode back to creation defaults.
   *
   * <p>Used both when cancelling an edit in the UI and after a supplier is successfully saved.
   * Resets {@code editingSupplierId}, {@code supplierName}, {@code supplierWebsite}, and {@code
   * supplierNotes} to empty strings and restores {@code supplierCategory} to {@code
   * DEFAULT_CATEGORY}.
   */
  public void cancelSupplierEdit() {
    this.editingSupplierId = "";
    this.supplierName = "";
    this.supplierCategory = DEFAULT_CATEGORY;
    this.supplierWebsite = "";
    this.supplierNotes = "";
  }

  /**
   * Deletes the identified supplier from the remote catalog and refreshes the displayed list.
   *
   * <p>Invoked from the delete action on a supplier table row. Verifies admin privileges via {@link
   * #ensureAdmin()}, delegates deletion to {@code adminCatalogClient.deleteSupplier} using the
   * session bearer token, notifies on success or {@link RemoteServiceException}, and reloads the
   * supplier table via {@link #loadSuppliers()}.
   *
   * @param id unique identifier of the supplier to remove
   * @return {@code PROJECTS_REDIRECT} if the user is not an administrator, or {@code null} to
   *     re-render the current view
   */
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

  /**
   * Checks whether the current session belongs to an administrator and notifies on failure.
   *
   * <p>Used as a guard before mutating supplier actions. Evaluates {@code userSession.isAdmin()}
   * and emits an {@code "Administrator access required"} error message through {@code notifier}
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
   * Fetches the latest supplier list from the remote catalog service for display.
   *
   * <p>Called during page initialization and after create, update, or delete actions. Invokes
   * {@code adminCatalogClient.listSuppliers} with the session token; on {@link
   * RemoteServiceException}, resets {@code suppliers} to an empty list and displays the error via
   * {@code notifier}.
   */
  private void loadSuppliers() {
    try {
      suppliers = adminCatalogClient.listSuppliers(userSession.getToken());
    } catch (RemoteServiceException ex) {
      suppliers = List.of();
      notifier.addError(ex.getMessage());
    }
  }
}
