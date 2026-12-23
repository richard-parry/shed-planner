package com.shedplanner.service.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.service.domain.CatalogMaterial;
import com.shedplanner.service.domain.Supplier;
import com.shedplanner.service.repository.CatalogMaterialRepository;
import com.shedplanner.service.repository.SupplierRepository;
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
