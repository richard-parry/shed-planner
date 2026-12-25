package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.planner.domain.CatalogMaterial;
import com.shedplanner.planner.domain.Supplier;
import com.shedplanner.planner.dto.CatalogMaterialDto;
import com.shedplanner.planner.dto.SaveCatalogMaterialRequest;
import com.shedplanner.planner.dto.SaveSupplierRequest;
import com.shedplanner.planner.dto.SupplierDto;
import com.shedplanner.planner.repository.CatalogMaterialRepository;
import com.shedplanner.planner.repository.SupplierRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {

  @Mock private SupplierRepository supplierRepository;
  @Mock private CatalogMaterialRepository catalogMaterialRepository;

  private CatalogService service;

  @BeforeEach
  void setUp() {
    service = new CatalogService(supplierRepository, catalogMaterialRepository);
  }

  @Test
  void managesSupplierCrudAndConflictChecks() {
    UUID id = UUID.randomUUID();
    Supplier saved = new Supplier("Jewson", "BUILDING_MATERIAL", "https://jewson.co.uk", "Notes");
    saved.setId(id);
    when(supplierRepository.findAllByOrderByNameAsc()).thenReturn(List.of(saved));
    when(supplierRepository.existsByName("Jewson")).thenReturn(false);
    when(supplierRepository.save(any(Supplier.class))).thenAnswer(inv -> inv.getArgument(0));
    when(supplierRepository.findById(id)).thenReturn(Optional.of(saved));
    when(catalogMaterialRepository.existsBySupplierId(id)).thenReturn(false);

    assertThat(service.listSuppliers()).hasSize(1);

    SupplierDto created =
        service.createSupplier(
            new SaveSupplierRequest(
                " Jewson ", "building_material", " https://jewson.co.uk ", null));
    assertThat(created.name()).isEqualTo("Jewson");
    assertThat(created.category()).isEqualTo("BUILDING_MATERIAL");
    assertThat(created.notes()).isEmpty();

    SupplierDto updated =
        service.updateSupplier(
            id, new SaveSupplierRequest("Jewson UK", "CONSUMABLE", null, "Updated"));
    assertThat(updated.name()).isEqualTo("Jewson UK");
    assertThat(updated.category()).isEqualTo("CONSUMABLE");
    assertThat(updated.website()).isEmpty();

    service.deleteSupplier(id);
    verify(supplierRepository).delete(saved);

    when(supplierRepository.existsByName("Duplicate")).thenReturn(true);
    assertThatThrownBy(
            () ->
                service.createSupplier(
                    new SaveSupplierRequest("Duplicate", "BUILDING_MATERIAL", "", "")))
        .isInstanceOf(CatalogConflictException.class);

    assertThatThrownBy(
            () -> service.createSupplier(new SaveSupplierRequest("BadCat", "INVALID", "", "")))
        .isInstanceOf(IllegalArgumentException.class);

    when(catalogMaterialRepository.existsBySupplierId(id)).thenReturn(true);
    assertThatThrownBy(() -> service.deleteSupplier(id))
        .isInstanceOf(CatalogConflictException.class);
  }

  @Test
  void managesCatalogMaterialCrudAndLookups() {
    UUID supId = UUID.randomUUID();
    UUID matId = UUID.randomUUID();
    Supplier supplier = new Supplier("Travis Perkins", "BUILDING_MATERIAL", "", "");
    supplier.setId(supId);
    CatalogMaterial material =
        new CatalogMaterial(
            "osb3_18mm",
            "18mm OSB3",
            "BUILDING_MATERIAL",
            "sheets",
            new BigDecimal("28.50"),
            supplier);
    material.setId(matId);

    when(catalogMaterialRepository.findAllByOrderByDisplayNameAsc()).thenReturn(List.of(material));
    when(catalogMaterialRepository.findAll()).thenReturn(List.of(material));
    when(catalogMaterialRepository.existsByMaterialKey("osb3_18mm")).thenReturn(false);
    when(supplierRepository.findById(supId)).thenReturn(Optional.of(supplier));
    when(catalogMaterialRepository.save(any(CatalogMaterial.class)))
        .thenAnswer(inv -> inv.getArgument(0));
    when(catalogMaterialRepository.findById(matId)).thenReturn(Optional.of(material));

    assertThat(service.listMaterials()).hasSize(1);
    Map<String, CatalogMaterial> byKey = service.findAllMaterialsByKey();
    assertThat(byKey).containsKey("osb3_18mm");

    CatalogMaterialDto created =
        service.createMaterial(
            new SaveCatalogMaterialRequest(
                " osb3_18mm ",
                " 18mm OSB3 ",
                "building_material",
                " sheets ",
                new BigDecimal("28.50"),
                supId));
    assertThat(created.materialKey()).isEqualTo("osb3_18mm");
    assertThat(created.supplierName()).isEqualTo("Travis Perkins");

    CatalogMaterialDto updated =
        service.updateMaterial(
            matId,
            new SaveCatalogMaterialRequest(
                "osb3_18mm_v2",
                "Updated OSB3",
                "CONSUMABLE",
                "boards",
                new BigDecimal("31.00"),
                supId));
    assertThat(updated.materialKey()).isEqualTo("osb3_18mm_v2");
    assertThat(updated.unitCost()).isEqualByComparingTo("31.00");

    service.deleteMaterial(matId);
    verify(catalogMaterialRepository).delete(material);

    when(catalogMaterialRepository.existsByMaterialKey("dup")).thenReturn(true);
    assertThatThrownBy(
            () ->
                service.createMaterial(
                    new SaveCatalogMaterialRequest(
                        "dup", "Dup", "BUILDING_MATERIAL", "m", BigDecimal.ONE, supId)))
        .isInstanceOf(CatalogConflictException.class);

    UUID missingId = UUID.randomUUID();
    when(catalogMaterialRepository.findById(missingId)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.deleteMaterial(missingId))
        .isInstanceOf(CatalogNotFoundException.class);
  }
}
