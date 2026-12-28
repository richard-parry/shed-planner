package com.shedplanner.planner.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.planner.domain.CatalogMaterial;
import com.shedplanner.planner.domain.Supplier;
import com.shedplanner.planner.repository.CatalogMaterialRepository;
import com.shedplanner.planner.repository.SupplierRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CatalogDataSeederTest {

  @Mock private SupplierRepository supplierRepository;
  @Mock private CatalogMaterialRepository catalogMaterialRepository;

  @Test
  void seedsMissingSuppliersAndMaterials() {
    Map<String, Supplier> savedSuppliers = new HashMap<>();
    when(supplierRepository.findByName(any()))
        .thenAnswer(inv -> Optional.ofNullable(savedSuppliers.get(inv.getArgument(0))));
    when(supplierRepository.save(any(Supplier.class)))
        .thenAnswer(
            inv -> {
              Supplier s = inv.getArgument(0);
              savedSuppliers.put(s.getName(), s);
              return s;
            });
    when(catalogMaterialRepository.existsByMaterialKey(any())).thenReturn(false);

    CatalogDataSeeder seeder = new CatalogDataSeeder(supplierRepository, catalogMaterialRepository);
    seeder.run(null);

    verify(supplierRepository, atLeastOnce()).save(any(Supplier.class));
    verify(catalogMaterialRepository, atLeastOnce()).save(any(CatalogMaterial.class));
    verify(supplierRepository, atLeastOnce()).findByName("Shed Base Kits");
    verify(supplierRepository, atLeastOnce()).findByName("Roofing Megastore");
    verify(supplierRepository, atLeastOnce()).findByName("Ruby UK");
    verify(supplierRepository, atLeastOnce()).findByName("eDecks");
    verify(supplierRepository, atLeastOnce()).findByName("Decking Delivery");
    verify(supplierRepository, atLeastOnce()).findByName("Materials Market");
    verify(catalogMaterialRepository).existsByMaterialKey("cladding_shiplap");
    verify(catalogMaterialRepository).existsByMaterialKey("roofing_bitumen_sheets");
    verify(catalogMaterialRepository).existsByMaterialKey("roofing_polycarbonate_sheets");
    verify(catalogMaterialRepository).existsByMaterialKey("roofing_fibre_cement_sheets");
    verify(catalogMaterialRepository).existsByMaterialKey("upvc_bifold_doors_2400");
    verify(catalogMaterialRepository).existsByMaterialKey("upvc_bifold_doors_3000");
    verify(catalogMaterialRepository).existsByMaterialKey("roof_gutter_length");
    verify(catalogMaterialRepository).existsByMaterialKey(QuickJackPlanCalculator.KEY_PILE);
    verify(catalogMaterialRepository)
        .existsByMaterialKey(QuickJackPlanCalculator.KEY_CORNER_BRACKET);
    verify(catalogMaterialRepository).existsByMaterialKey(QuickJackPlanCalculator.KEY_T_BRACKET);
    verify(catalogMaterialRepository)
        .existsByMaterialKey(QuickJackPlanCalculator.KEY_CROSS_BRACKET);
    verify(catalogMaterialRepository).existsByMaterialKey(QuickJackPlanCalculator.KEY_PLATE_6IN);
    verify(catalogMaterialRepository).existsByMaterialKey(QuickJackPlanCalculator.KEY_PLATE_8IN);
    verify(catalogMaterialRepository).existsByMaterialKey(QuickJackPlanCalculator.KEY_PLATE_10IN);
    verify(catalogMaterialRepository).existsByMaterialKey(QuickJackPlanCalculator.KEY_PLATE_12IN);
  }

  @Test
  void skipsExistingSuppliersAndMaterialsIdempotently() {
    when(supplierRepository.findByName(any()))
        .thenAnswer(
            inv -> Optional.of(new Supplier(inv.getArgument(0), "BUILDING_MATERIAL", "", "")));
    when(catalogMaterialRepository.existsByMaterialKey(any())).thenReturn(true);

    CatalogDataSeeder seeder = new CatalogDataSeeder(supplierRepository, catalogMaterialRepository);
    seeder.seedDefaults();

    verify(supplierRepository, never()).save(any(Supplier.class));
    verify(catalogMaterialRepository, never()).save(any(CatalogMaterial.class));
  }
}
