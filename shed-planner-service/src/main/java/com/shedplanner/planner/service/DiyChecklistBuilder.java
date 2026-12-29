package com.shedplanner.planner.service;

import com.shedplanner.planner.dto.ChecklistItemDto;
import com.shedplanner.planner.dto.DiyChecklistDto;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Builds a tailored DIY checklist covering tools/PPE, base/roof gotchas, and cost tips. */
@SuppressWarnings("PMD.TooManyMethods")
final class DiyChecklistBuilder {

  private static final String CAT_PPE = "PPE";
  private static final String CAT_TOOLS = "Tools";
  private static final String CAT_BASE = "Base";
  private static final String CAT_ROOF = "Roof";
  private static final String CAT_COST = "Cost";
  private static final String ROOF_FELT = "felt";

  private static final double MIN_SHINGLE_PITCH_DEG = 15.0;
  private static final double TOOL_HIRE_AREA_THRESHOLD_M2 = 10.0;

  private DiyChecklistBuilder() {}

  /**
   * Builds a complete, project-tailored DIY checklist grouped into tools/PPE, base gotchas, roof
   * gotchas, and cost tips.
   *
   * <p>Called when assembling the shed build plan so users see actionable safety, construction, and
   * budget items alongside persisted completion checkboxes.
   *
   * <p>Internally, it normalizes a {@code null} {@code completedKeys} set to {@code Set.of()} and
   * delegates each checklist section to its dedicated builder helper.
   *
   * @param params validated shed configuration parameters
   * @param calc computed structural, timber, and area results for the shed
   * @param completedKeys set of checklist item keys already marked complete by the user, or {@code
   *     null}
   * @return assembled {@link DiyChecklistDto} containing all four checklist sections
   */
  static DiyChecklistDto build(
      ShedParameters params, ShedCalculationResult calc, Set<String> completedKeys) {
    Set<String> done = completedKeys == null ? Set.of() : completedKeys;
    return new DiyChecklistDto(
        buildToolsAndPpe(params, done),
        buildBaseGotchas(params, calc, done),
        buildRoofGotchas(params, calc, done),
        buildCostTips(params, calc, done));
  }

  /**
   * Builds the required PPE and tool checklist tailored to the shed's base, roof, cladding,
   * openings, insulation, and finish options.
   *
   * <p>Used by {@link #build} to populate the preparation checklist before construction starts.
   *
   * <p>Internally, it adds core PPE and carpentry tools, delegates base/roofing/cladding tool
   * selection to specialized helpers, and appends conditional items for bi-fold lintels, uPVC
   * glazing, double or stable door hardware, PIR insulation, exterior coatings, and windows.
   *
   * @param params shed configuration parameters
   * @param done non-null set of completed item keys
   * @return immutable list of tools and PPE checklist items
   */
  private static List<ChecklistItemDto> buildToolsAndPpe(ShedParameters params, Set<String> done) {
    List<ChecklistItemDto> items = new ArrayList<>();
    items.add(
        new ChecklistItemDto(
            "ppe_eyes_ears",
            CAT_PPE,
            "Safety glasses & ear defenders",
            "Wear continuously when cutting timber, sheet goods, or operating compactors/drivers.",
            true,
            done.contains("ppe_eyes_ears")));
    items.add(
        new ChecklistItemDto(
            "ppe_dust_mask",
            CAT_PPE,
            "FFP2 / FFP3 dust mask",
            "Essential when sawing OSB3 boards, pressure-treated timber, or handling dry"
                + " aggregates/cement.",
            true,
            done.contains("ppe_dust_mask")));
    items.add(
        new ChecklistItemDto(
            "ppe_gloves_boots",
            CAT_PPE,
            "Heavy-duty work gloves & steel-toe boots",
            "Protects hands against splinters/sheet edges and feet when moving timber, slabs, or"
                + " ground hardware.",
            true,
            done.contains("ppe_gloves_boots")));
    items.add(
        new ChecklistItemDto(
            "tools_saw",
            CAT_TOOLS,
            "Circular saw or mitre saw",
            "For fast, square cuts on floor joists, wall studs, plates, and rafters.",
            true,
            done.contains("tools_saw")));
    items.add(
        new ChecklistItemDto(
            "tools_drill_driver",
            CAT_TOOLS,
            "Cordless combi drill & impact driver",
            "With wood drill bits for pilot holes and Torx/PZ driver bits for structural screws.",
            true,
            done.contains("tools_drill_driver")));
    items.add(
        new ChecklistItemDto(
            "tools_measure_level",
            CAT_TOOLS,
            "5m tape measure, 1200mm spirit level, speed square & string line",
            "Core marking, squaring, plumb checking, and diagonal verification kit.",
            true,
            done.contains("tools_measure_level")));
    items.add(
        new ChecklistItemDto(
            "tools_handsaw_chisel",
            CAT_TOOLS,
            "Handsaw & wood chisel",
            "Finish birdsmouth notch corners cleanly without over-cutting rafter depth.",
            true,
            done.contains("tools_handsaw_chisel")));
    items.add(
        new ChecklistItemDto(
            "tools_clamps_stapler",
            CAT_TOOLS,
            "Clamps, utility knife & heavy-duty staple gun",
            "Hold walls square solo and fix breather membrane neatly without tearing.",
            true,
            done.contains("tools_clamps_stapler")));
    items.add(
        new ChecklistItemDto(
            "tools_ladder",
            CAT_TOOLS,
            "Stepladder / hop-up platform",
            "Safe working platform for lifting rafters, roof decking, and weatherproofing.",
            true,
            done.contains("tools_ladder")));

    addBaseTools(items, params.baseMaterial(), done);
    addRoofingTools(items, params.roofingMaterial(), done);
    addCladdingTools(items, params.cladding(), done);
    if (params.parsedDoorType().isFullOpeningBiFold()) {
      items.add(
          new ChecklistItemDto(
              "tools_bifold_lintel",
              CAT_TOOLS,
              "Laser level & straightedge for structural bi-fold lintel check",
              "Verifies threshold is dead level (<2mm) and header shows zero sag before hanging"
                  + " 2.4m/3.0m bi-fold tracks.",
              true,
              done.contains("tools_bifold_lintel")));
    }
    if (params.hasUpvcOpenings()) {
      items.add(
          new ChecklistItemDto(
              "tools_upvc_install",
              CAT_TOOLS,
              "Glazing shovel/paddle, bridge packers, low-expansion foam & neutral silicone",
              "Required to de-glaze uPVC frames, toe-and-heel glass packs, and seal without bowing"
                  + " frames or degrading seals.",
              true,
              done.contains("tools_upvc_install")));
    }
    if (params.parsedDoorType() == ShedDoorType.DOUBLE) {
      items.add(
          new ChecklistItemDto(
              "tools_double_door_hardware",
              CAT_TOOLS,
              "3 pairs heavy-duty T-hinges, top/bottom shoot bolts, cover strip & padbolt",
              "Supports twin ledged-and-braced door leaves, locks the passive leaf top/bottom, and"
                  + " weather-seals the central meeting stile.",
              true,
              done.contains("tools_double_door_hardware")));
    }
    if (params.isStableDoor()) {
      items.add(
          new ChecklistItemDto(
              "tools_stable_door_hardware",
              CAT_TOOLS,
              "4 T-hinges, dual latches, weather drip bar & slide bolt",
              "Hangs the split upper and lower leaves independently while preventing rain tracking"
                  + " across the horizontal joint.",
              true,
              done.contains("tools_stable_door_hardware")));
    }
    if (params.insulationSpec().isInsulated()) {
      items.add(
          new ChecklistItemDto(
              "tools_insulation_kit",
              CAT_TOOLS,
              "Long-blade insulation saw, straightedge & foil tape dispenser",
              "Produces tight friction-fit PIR cuts without thermal gaps and seals vapour joints"
                  + " cleanly.",
              true,
              done.contains("tools_insulation_kit")));
    }
    if (params.finishSpec().requiresCoatingTins()) {
      items.add(
          new ChecklistItemDto(
              "tools_exterior_finish",
              CAT_TOOLS,
              "Wide masonry/shed paint brush, dust sheet & stirrer",
              "Applies two even coats of "
                  + params.finishSpec().finishColour()
                  + " "
                  + params.finishSpec().finishType()
                  + " in dry weather above 10°C.",
              false,
              done.contains("tools_exterior_finish")));
    }
    if (params.includeWindows()) {
      items.add(
          new ChecklistItemDto(
              "tools_window_sealing",
              CAT_TOOLS,
              "Exterior silicone sealant, caulk gun & window drip flashings",
              "Weatherproofs shed window frames and prevents rainwater tracking behind cladding.",
              true,
              done.contains("tools_window_sealing")));
    }
    return List.copyOf(items);
  }

  /**
   * Appends foundation-specific tool checklist items matching the selected base material.
   *
   * <p>Used by {@link #buildToolsAndPpe} so builders prepare the right compaction, digging, or
   * levelling tools for their chosen base.
   *
   * <p>Internally, it lowercases {@code baseMaterial} and matches keywords in priority order:
   * concrete slab, grid/gravel, QuickJack screw piles, ground screws, elevated timber piers, or
   * default paving slabs.
   *
   * @param items mutable checklist collector
   * @param baseMaterial configured base material name
   * @param done non-null set of completed item keys
   */
  private static void addBaseTools(
      List<ChecklistItemDto> items, String baseMaterial, Set<String> done) {
    String lower = baseMaterial.toLowerCase(Locale.ROOT);
    if (lower.contains("concrete")) {
      items.add(
          new ChecklistItemDto(
              "tools_base_concrete",
              CAT_TOOLS,
              "Spade, whacker plate hire, mixer/wheelbarrow, shuttering & screed beam",
              "Prepares a compacted MOT Type 1 sub-base and lets you tamp/level the poured slab.",
              true,
              done.contains("tools_base_concrete")));
    } else if (lower.contains("grid") || lower.contains("gravel")) {
      items.add(
          new ChecklistItemDto(
              "tools_base_grids_gravel",
              CAT_TOOLS,
              "Spade, landscape rake, whacker plate hire & weed-membrane shears",
              "Levels sub-base cleanly, compacts hardcore in layers, and trims geotextile"
                  + " membrane.",
              true,
              done.contains("tools_base_grids_gravel")));
    } else if (lower.contains("quickjack") || lower.contains("quick jack")) {
      items.add(
          new ChecklistItemDto(
              "tools_base_quickjack",
              CAT_TOOLS,
              "Club hammer/mallet, spanner/ratchet for jack levelling, laser/spirit level &"
                  + " weed-membrane shears",
              "Drives QuickJack screw piles cleanly, trims weed membrane, and fine-tunes the"
                  + " 200mm (8in) adjustable bearing plates level.",
              true,
              done.contains("tools_base_quickjack")));
    } else if (lower.contains("screw")) {
      items.add(
          new ChecklistItemDto(
              "tools_base_ground_screws",
              CAT_TOOLS,
              "Ground screw driver bar (or hired electric driver), laser/spirit level & spanner set",
              "Drives screws plumb to a consistent datum height and tightens bearer brackets.",
              true,
              done.contains("tools_base_ground_screws")));
    } else if (lower.contains("elevated") || lower.contains("timber")) {
      items.add(
          new ChecklistItemDto(
              "tools_base_elevated",
              CAT_TOOLS,
              "Post-hole digger/spade, laser/spirit level & socket set",
              "Digs firm pier footings, sets heights accurately, and drives coach bolts into"
                  + " bearers.",
              true,
              done.contains("tools_base_elevated")));
    } else {
      items.add(
          new ChecklistItemDto(
              "tools_base_slabs",
              CAT_TOOLS,
              "Spade, whacker plate hire, rubber mallet & bolster chisel",
              "Compacts MOT Type 1 sub-base and beds/cuts paving slabs flush without cracking.",
              true,
              done.contains("tools_base_slabs")));
    }
  }

  /**
   * Appends roof-covering installation tools matching the selected roofing material.
   *
   * <p>Used by {@link #buildToolsAndPpe} to highlight material-specific cutting, safety, and
   * adhesive tools such as nibblers for metal or FFP3 respirators for fibre cement.
   *
   * <p>Internally, it lowercases {@code roofingMaterial} and branches across bitumen sheets,
   * polycarbonate, fibre cement, EPDM, metal, liquid membrane, or fallback roofing felt/shingles.
   *
   * @param items mutable checklist collector
   * @param roofingMaterial configured roofing material name
   * @param done non-null set of completed item keys
   */
  private static void addRoofingTools(
      List<ChecklistItemDto> items, String roofingMaterial, Set<String> done) {
    String lower = roofingMaterial.toLowerCase(Locale.ROOT);
    if (lower.contains("bitumen")) {
      items.add(
          new ChecklistItemDto(
              "tools_roof_bitumen",
              CAT_TOOLS,
              "Lubricated saw blade, bitumen-capped nails/EPDM screws & eaves filler strips",
              "Prevents blade binding in bitumen and seals corrugated crests cleanly without"
                  + " crushing profiles.",
              true,
              done.contains("tools_roof_bitumen")));
    } else if (lower.contains("polycarbonate")) {
      items.add(
          new ChecklistItemDto(
              "tools_roof_polycarbonate",
              CAT_TOOLS,
              "Fine-tooth plastic saw blade, oversized drill bit, crest spacers & neutral silicone",
              "Drills thermal expansion holes without cracking and avoids acetic-cure silicone"
                  + " damage.",
              true,
              done.contains("tools_roof_polycarbonate")));
    } else if (lower.contains("fibre") || lower.contains("fiber") || lower.contains("cement")) {
      items.add(
          new ChecklistItemDto(
              "tools_roof_fibre_cement",
              CAT_TOOLS,
              "FFP3 silica-dust respirator, low-speed saw, crawling boards & oversized drill bit",
              "NEVER use an angle grinder on fibre cement and never walk directly on sheets.",
              true,
              done.contains("tools_roof_fibre_cement")));
    } else if (lower.contains("epdm")) {
      items.add(
          new ChecklistItemDto(
              "tools_roof_epdm",
              CAT_TOOLS,
              "Adhesive rollers, seam roller, heavy shears & soft broom",
              "Applies water-based deck glue evenly and pushes trapped air out of the EPDM sheet.",
              true,
              done.contains("tools_roof_epdm")));
    } else if (lower.contains("metal")) {
      items.add(
          new ChecklistItemDto(
              "tools_roof_metal",
              CAT_TOOLS,
              "Tin snips / electric nibbler & hex driver",
              "Cuts sheets cleanly (never use an angle grinder) and drives EPDM-washer tek screws.",
              true,
              done.contains("tools_roof_metal")));
    } else if (lower.contains("liquid")) {
      items.add(
          new ChecklistItemDto(
              "tools_roof_liquid",
              CAT_TOOLS,
              "Solvent-resistant roller/brush, mixing paddle & scrim scissors",
              "Applies primer, joint scrim tape, and waterproof membrane evenly across OSB.",
              true,
              done.contains("tools_roof_liquid")));
    } else {
      items.add(
          new ChecklistItemDto(
              "tools_roof_felt",
              CAT_TOOLS,
              "Hook-blade utility knife, clout hammer & adhesive brush",
              "Cuts roofing felt/shingles accurately without scoring underlying OSB3 boards.",
              true,
              done.contains("tools_roof_felt")));
    }
  }

  /**
   * Appends cladding installation tools for either metal or timber exterior cladding.
   *
   * <p>Used by {@link #buildToolsAndPpe} to distinguish sheet-metal nibblers and cut-resistant
   * gloves from timber nailing and end-grain preservative tools.
   *
   * <p>Internally, it checks whether lowercased {@code cladding} contains {@code "metal"} and adds
   * the corresponding checklist entry.
   *
   * @param items mutable checklist collector
   * @param cladding configured cladding material name
   * @param done non-null set of completed item keys
   */
  private static void addCladdingTools(
      List<ChecklistItemDto> items, String cladding, Set<String> done) {
    String lower = cladding.toLowerCase(Locale.ROOT);
    if (lower.contains("metal")) {
      items.add(
          new ChecklistItemDto(
              "tools_cladding_metal",
              CAT_TOOLS,
              "Sheet metal nibbler & cut-resistant gloves",
              "Prevents sharp burr injuries and protects factory corrosion coating during cuts.",
              true,
              done.contains("tools_cladding_metal")));
    } else {
      items.add(
          new ChecklistItemDto(
              "tools_cladding_timber",
              CAT_TOOLS,
              "Nail gun or claw hammer & end-grain preservative brush",
              "Fixes cladding efficiently while sealing freshly cut timber ends against rot.",
              true,
              done.contains("tools_cladding_timber")));
    }
  }

  /**
   * Builds the base-preparation gotchas list covering general squareness/damp-proofing and
   * foundation-specific risks.
   *
   * <p>Used by {@link #build} to warn against common DIY foundation mistakes before framing begins.
   *
   * <p>Internally, it always adds diagonal squareness ({@code &lt;=5mm}), 150mm DPC isolation, and
   * splashback clearance items, then branches on lowercased {@code baseMaterial} for concrete,
   * grids, gravel, QuickJack (delegated to {@link QuickJackPlanCalculator#addChecklistGotchas}),
   * ground screws, elevated timber piers, or paving slabs.
   *
   * @param params shed configuration parameters
   * @param calc precomputed shed calculation results used for support/bearer counts and QuickJack
   *     gotchas
   * @param done non-null set of completed item keys
   * @return immutable list of base gotcha checklist items
   */
  private static List<ChecklistItemDto> buildBaseGotchas(
      ShedParameters params, ShedCalculationResult calc, Set<String> done) {
    List<ChecklistItemDto> items = new ArrayList<>();
    items.add(
        new ChecklistItemDto(
            "base_diagonals",
            CAT_BASE,
            "Diagonal squareness check (<=5mm tolerance)",
            "Measure corner-to-corner diagonals and adjust before fixing base bearers or floor"
                + " decking—an out-of-square base causes doors and roof sheets to bind.",
            true,
            done.contains("base_diagonals")));
    items.add(
        new ChecklistItemDto(
            "base_dpc_barrier",
            CAT_BASE,
            "150mm DPC barrier beneath timber",
            "Always isolate treated bearers and floor plates from concrete, slabs, or piers with"
                + " damp proof course strips to prevent wicking moisture.",
            true,
            done.contains("base_dpc_barrier")));
    items.add(
        new ChecklistItemDto(
            "base_clearance_drainage",
            CAT_BASE,
            "Splashback clearance & drainage fall",
            "Keep cladding bottom edges 75–150mm above finished ground and ensure surrounding soil"
                + " slopes away so rainwater cannot pool against the frame.",
            true,
            done.contains("base_clearance_drainage")));

    String lower = params.baseMaterial().toLowerCase(Locale.ROOT);
    if (lower.contains("concrete")) {
      items.add(
          new ChecklistItemDto(
              "base_concrete_footprint",
              CAT_BASE,
              "Size slab to exact footprint (no water-trapping ledge)",
              "Avoid pouring an oversized lip outside the cladding where rainwater bounces and runs"
                  + " under the sole plate.",
              true,
              done.contains("base_concrete_footprint")));
      items.add(
          new ChecklistItemDto(
              "base_concrete_cure",
              CAT_BASE,
              "Compact MOT Type 1 in thin layers & cure 48–72 hours",
              "Place sub-base in 50–75mm compacted lifts and wait at least 48–72 hours before"
                  + " loading heavy floor framing.",
              true,
              done.contains("base_concrete_cure")));
    } else if (lower.contains("grid")) {
      items.add(
          new ChecklistItemDto(
              "base_grids_geotextile",
              CAT_BASE,
              "Woven geotextile & angular pea gravel",
              "Lay weed membrane on a dead-level compacted MOT Type 1 bed and fill grids with"
                  + " angular shingle (avoid rounded pebbles that shift under load).",
              true,
              done.contains("base_grids_geotextile")));
    } else if (lower.contains("gravel")) {
      items.add(
          new ChecklistItemDto(
              "base_gravel_edging",
              CAT_BASE,
              "Retain edges with treated sleepers or kerbs",
              "Frame the gravel footprint with solid edging so stone cannot migrate outward and"
                  + " undermine bearer support.",
              true,
              done.contains("base_gravel_edging")));
    } else if (lower.contains("quickjack") || lower.contains("quick jack")) {
      QuickJackPlanCalculator.addChecklistGotchas(items, CAT_BASE, calc, done);
    } else if (lower.contains("screw")) {
      items.add(
          new ChecklistItemDto(
              "base_screws_utilities",
              CAT_BASE,
              "Check for underground services first",
              "Scan the dig zone for buried drains, water pipes, gas lines, or armoured cables"
                  + " before driving any ground screws.",
              true,
              done.contains("base_screws_utilities")));
      items.add(
          new ChecklistItemDto(
              "base_screws_alignment",
              CAT_BASE,
              String.format(
                  Locale.ROOT,
                  "Align all %d screws across %d bearer rows",
                  calc.activeGroundSupports(),
                  calc.activeBearerRows()),
              "Use a taut string line or laser datum so every mounting bracket lands in the same"
                  + " level plane before bolting down bearers.",
              true,
              done.contains("base_screws_alignment")));
    } else if (lower.contains("elevated") || lower.contains("timber")) {
      items.add(
          new ChecklistItemDto(
              "base_elevated_subsoil",
              CAT_BASE,
              "Set piers on firm subsoil & brace tall legs",
              "Never rest pier pads on soft topsoil; excavate to firm ground, bed on compacted"
                  + " hardcore, and add diagonal bracing if the frame sits high off the slope.",
              true,
              done.contains("base_elevated_subsoil")));
    } else {
      items.add(
          new ChecklistItemDto(
              "base_slabs_full_bed",
              CAT_BASE,
              "Full mortar or compacted sharp sand bed (no dot-and-dab)",
              "Bed every paving slab fully over compacted MOT Type 1; spot-bedding corners leads"
                  + " to cracked slabs and uneven settling.",
              true,
              done.contains("base_slabs_full_bed")));
    }
    return List.copyOf(items);
  }

  /**
   * Builds the roof-construction gotchas list covering birdsmouth depth, ventilation, drip edges,
   * roof geometry, roofing finish, and optional guttering.
   *
   * <p>Used by {@link #build} to surface structural and weatherproofing checks during Stage 4.
   *
   * <p>Internally, it adds universal checks for maximum birdsmouth depth, cold-roof eaves
   * ventilation, and drip edges, delegates roof-shape and roofing-material checks to helper
   * methods, and appends a {@code 1:350} gutter fall check if {@code params.includeGuttering()} is
   * true.
   *
   * @param params shed configuration parameters
   * @param calc precomputed shed calculation results providing birdsmouth limits and pitch
   * @param done non-null set of completed item keys
   * @return immutable list of roof gotcha checklist items
   */
  private static List<ChecklistItemDto> buildRoofGotchas(
      ShedParameters params, ShedCalculationResult calc, Set<String> done) {
    List<ChecklistItemDto> items = new ArrayList<>();
    items.add(
        new ChecklistItemDto(
            "roof_birdsmouth_depth",
            CAT_ROOF,
            String.format(
                Locale.ROOT,
                "Birdsmouth notch depth limit (%dmm max)",
                calc.birdsmouthSpec().maxAllowedDepthMm()),
            String.format(
                Locale.ROOT,
                "Never notch more than one-third of the %s rafter depth. Stop the circular saw"
                    + " short and finish the inside corner with a handsaw.",
                calc.rafterSection().displayLabel()),
            true,
            done.contains("roof_birdsmouth_depth")));
    items.add(
        new ChecklistItemDto(
            "roof_eaves_ventilation",
            CAT_ROOF,
            "Cold-roof eaves ventilation",
            "Maintain airflow at eaves/overhangs so warm humid air does not condense underneath"
                + " the 18mm OSB3 roof deck and trigger rot.",
            true,
            done.contains("roof_eaves_ventilation")));
    items.add(
        new ChecklistItemDto(
            "roof_drip_edges",
            CAT_ROOF,
            "Drip edges & 30–50mm gutter overhang",
            "Install drip trims along lower eaves and overhang roof covering cleanly into guttering"
                + " so rainwater never tracks back onto fascias.",
            true,
            done.contains("roof_drip_edges")));

    addRoofTypeGotchas(items, params.roofType(), calc, done);
    addRoofingMaterialGotchas(items, params.roofingMaterial(), calc, done);
    if (params.includeGuttering()) {
      items.add(
          new ChecklistItemDto(
              "roof_gutter_fall",
              CAT_ROOF,
              "Check 1:350 gutter fall & bracket spacing (<=750mm)",
              "Slope gutters steadily toward the running outlet and discharge downpipes into a"
                  + " water butt or soakaway well clear of the shed foundation.",
              true,
              done.contains("roof_gutter_fall")));
    }
    return List.copyOf(items);
  }

  /**
   * Appends roof-geometry gotchas and, when required by span, an intermediate purlin warning.
   *
   * <p>Used by {@link #buildRoofGotchas} to tailor structural reminders for flat, pent, lean-to,
   * gambrel/barn, or apex roofs.
   *
   * <p>Internally, it matches lowercased {@code roofType} for flat, pent, lean-to, gambrel/barn, or
   * default apex rules, and appends a purlin warning if {@code calc.requiresIntermediatePurlin()}
   * is true.
   *
   * @param items mutable checklist collector
   * @param roofType configured roof type name
   * @param calc precomputed shed calculation results providing roof pitch and clear span
   * @param done non-null set of completed item keys
   */
  private static void addRoofTypeGotchas(
      List<ChecklistItemDto> items, String roofType, ShedCalculationResult calc, Set<String> done) {
    String lower = roofType.toLowerCase(Locale.ROOT);
    if (lower.contains("flat")) {
      items.add(
          new ChecklistItemDto(
              "roof_flat_fall",
              CAT_ROOF,
              String.format(
                  Locale.ROOT,
                  "Maintain calculated %.1f deg flat-roof fall",
                  calc.roofPitchDegrees()),
              "Verify the high-to-low wall height difference before decking so rainwater drains"
                  + " reliably without ponding; EPDM or liquid membrane suits shallow falls best.",
              true,
              done.contains("roof_flat_fall")));
    } else if (lower.contains("pent")) {
      items.add(
          new ChecklistItemDto(
              "roof_pent_fall",
              CAT_ROOF,
              String.format(Locale.ROOT, "Maintain %.1f deg minimum fall", calc.roofPitchDegrees()),
              "Verify the high-to-low wall height difference before sheeting so water drains"
                  + " cleanly off the rear eaves without ponding.",
              true,
              done.contains("roof_pent_fall")));
    } else if (lower.contains("lean")) {
      items.add(
          new ChecklistItemDto(
              "roof_lean_to_flashing",
              CAT_ROOF,
              String.format(
                  Locale.ROOT,
                  "Maintain %.1f deg fall & fit wall flashing",
                  calc.roofPitchDegrees()),
              "Use proper lead/flexible flashing where the lean-to meets the adjoining wall to"
                  + " prevent rainwater tracking behind the shed.",
              true,
              done.contains("roof_lean_to_flashing")));
    } else if (lower.contains("barn") || lower.contains("gambrel")) {
      items.add(
          new ChecklistItemDto(
              "roof_gambrel_gussets",
              CAT_ROOF,
              "Reinforce gambrel knuckle joints",
              "Glue and screw double-sided 18mm OSB gusset plates at every knuckle joint and fit"
                  + " collar ties before loading the roof deck.",
              true,
              done.contains("roof_gambrel_gussets")));
    } else {
      items.add(
          new ChecklistItemDto(
              "roof_apex_ties",
              CAT_ROOF,
              "Fit ceiling/eaves ties & crown rafters upward",
              "Sight along each rafter and face any slight bow upward; fit ties before decking so"
                  + " opposing walls cannot spread outward.",
              true,
              done.contains("roof_apex_ties")));
    }

    if (calc.requiresIntermediatePurlin()) {
      items.add(
          new ChecklistItemDto(
              "roof_intermediate_purlin",
              CAT_ROOF,
              "Intermediate purlin required for this span",
              String.format(
                  Locale.ROOT,
                  "Clear span (%.2fm) exceeds single-span guidance—install an intermediate purlin"
                      + " with solid wall/post bearing to prevent roof sag.",
                  calc.roofClearSpanM()),
              true,
              done.contains("roof_intermediate_purlin")));
    }
  }

  /**
   * Appends weatherproofing gotchas tailored to the selected roofing material.
   *
   * <p>Used by {@link #buildRoofGotchas} to warn about temperature limits, adhesives, overlaps, or
   * crest fixings for the chosen roof covering.
   *
   * <p>Internally, it first checks sheet-roofing materials via {@link #addSheetRoofingGotchas}; if
   * unhandled, it checks for EPDM, shingles (via {@link #addShingleGotcha}), metal, liquid
   * membrane, or falls back to standard roofing felt overlap guidance.
   *
   * @param items mutable checklist collector
   * @param roofingMaterial configured roofing material name
   * @param calc precomputed shed calculation results used for shingle pitch checks
   * @param done non-null set of completed item keys
   */
  private static void addRoofingMaterialGotchas(
      List<ChecklistItemDto> items,
      String roofingMaterial,
      ShedCalculationResult calc,
      Set<String> done) {
    String lower = roofingMaterial.toLowerCase(Locale.ROOT);
    if (addSheetRoofingGotchas(items, lower, done)) {
      return;
    }
    if (lower.contains("epdm")) {
      items.add(
          new ChecklistItemDto(
              "roof_epdm_adhesives",
              CAT_ROOF,
              "Relax EPDM & match adhesives",
              "Unroll EPDM for 30 minutes before gluing. Use water-based deck adhesive on the"
                  + " field and contact adhesive on perimeters only, in dry weather >=5°C.",
              true,
              done.contains("roof_epdm_adhesives")));
    } else if (lower.contains("shingle")) {
      addShingleGotcha(items, calc, done);
    } else if (lower.contains("metal")) {
      items.add(
          new ChecklistItemDto(
              "roof_metal_condensation",
              CAT_ROOF,
              "Condensation fleece & crest fixings",
              "Use anti-condensation fleece or a vapour barrier underneath, drive EPDM-washer"
                  + " screws through sheet crests, and never cut with an abrasive disc.",
              true,
              done.contains("roof_metal_condensation")));
    } else if (lower.contains("liquid")) {
      items.add(
          new ChecklistItemDto(
              "roof_liquid_primer",
              CAT_ROOF,
              "Prime & scrim-tape OSB joints first",
              "Reinforce every sheet joint and edge trim with scrim tape before the topcoat;"
                  + " apply only in dry weather above 5°C.",
              true,
              done.contains("roof_liquid_primer")));
    } else {
      items.add(
          new ChecklistItemDto(
              "roof_felt_overlaps",
              CAT_ROOF,
              "Felt overlaps & hidden nail lines",
              "Work bottom-up with 75–100mm laps, avoid nailing through exposed overlaps, and warm"
                  + " rolls indoors beforehand if laying in cold weather.",
              true,
              done.contains("roof_felt_overlaps")));
    }
  }

  /**
   * Conditionally appends gotchas for profiled or rigid sheet roofing materials.
   *
   * <p>Used by {@link #addRoofingMaterialGotchas} to handle bitumen corrugated sheets,
   * polycarbonate, and fibre-cement sheets before checking membrane or felt coverings.
   *
   * <p>Internally, it tests {@code lower} against {@code "bitumen"}, {@code "polycarbonate"}, and
   * {@code "fibre"}/{@code "fiber"}/{@code "cement"}, returning {@code true} as soon as one matches
   * and its checklist item is added.
   *
   * @param items mutable checklist collector
   * @param lower lowercased roofing material string
   * @param done non-null set of completed item keys
   * @return {@code true} if a sheet-roofing gotcha was added, {@code false} otherwise
   */
  private static boolean addSheetRoofingGotchas(
      List<ChecklistItemDto> items, String lower, Set<String> done) {
    if (lower.contains("bitumen")) {
      items.add(
          new ChecklistItemDto(
              "roof_bitumen_sheets",
              CAT_ROOF,
              "Max 70mm eaves overhang & crest fixings",
              "Lay away from prevailing wind, cap eaves overhang at 50–70mm to avoid warm-weather"
                  + " droop, and fix strictly through crests (18–20 nails/screws per sheet).",
              true,
              done.contains("roof_bitumen_sheets")));
      return true;
    }
    if (lower.contains("polycarbonate")) {
      items.add(
          new ChecklistItemDto(
              "roof_polycarbonate_uv",
              CAT_ROOF,
              "UV side UP & 3–4mm oversized expansion holes",
              "Check protective film to place UV face UP, use crest spacers/EPDM buttons without"
                  + " overtightening, and never use acetic silicone or PVC tape.",
              true,
              done.contains("roof_polycarbonate_uv")));
      return true;
    }
    if (lower.contains("fibre") || lower.contains("fiber") || lower.contains("cement")) {
      items.add(
          new ChecklistItemDto(
              "roof_fibre_cement_mitre",
              CAT_ROOF,
              "Mitre 4-sheet corners, pre-drill crests & wear FFP3",
              "Cut internal 4-sheet corners at 45 deg, pre-drill 2mm oversized holes in 2nd & 5th"
                  + " crests, cut outdoors at low speed (NO angle grinder), and use crawling boards.",
              true,
              done.contains("roof_fibre_cement_mitre")));
      return true;
    }
    return false;
  }

  /**
   * Appends a felt-shingle pitch warning or standard shingle installation reminder.
   *
   * <p>Used by {@link #addRoofingMaterialGotchas} when shingles are selected so low-pitch roofs
   * receive an explicit waterproofing warning.
   *
   * <p>Internally, it compares {@code calc.roofPitchDegrees()} against {@code 15.0} degrees;
   * pitches below {@code 15.0} trigger a low-pitch warning recommending full underlay or
   * EPDM/metal, while steeper pitches get a standard stagger-and-temperature check.
   *
   * @param items mutable checklist collector
   * @param calc precomputed shed calculation results providing roof pitch in degrees
   * @param done non-null set of completed item keys
   */
  private static void addShingleGotcha(
      List<ChecklistItemDto> items, ShedCalculationResult calc, Set<String> done) {
    if (calc.roofPitchDegrees() < MIN_SHINGLE_PITCH_DEG) {
      items.add(
          new ChecklistItemDto(
              "roof_shingles_low_pitch",
              CAT_ROOF,
              "Low-pitch felt shingle warning",
              String.format(
                  Locale.ROOT,
                  "Felt shingles normally require >=15 deg pitch, but this roof is %.1f deg."
                      + " Add a full waterproof underlay or consider switching to EPDM/metal.",
                  calc.roofPitchDegrees()),
              true,
              done.contains("roof_shingles_low_pitch")));
      return;
    }
    items.add(
        new ChecklistItemDto(
            "roof_shingles_pitch",
            CAT_ROOF,
            "Shingle pitch & warm installation",
            "Confirm roof stays >=15 deg, stagger starter/course overlaps, and avoid bending"
                + " brittle shingles in near-freezing temperatures.",
            true,
            done.contains("roof_shingles_pitch")));
  }

  /**
   * Builds optional cost-saving and value-engineering tips tailored to the shed specification.
   *
   * <p>Used by {@link #build} to highlight practical ways to lower material and tool costs without
   * compromising structural durability.
   *
   * <p>Internally, it adds universal tips for timber-merchant quotes, offcut-noggin reuse (summing
   * offcut noggins across floor, wall, and roof plans), bulk-bag deliveries, and end-grain
   * preservative, plus conditional tips for 400mm-to-600mm centres, non-solid-base support vs
   * joist-depth tradeoffs, EPDM vs felt lifecycle, feather-edge cladding savings, and weekend tool
   * hire for sheds {@code >= 10.0} m2.
   *
   * @param params shed configuration parameters
   * @param calc precomputed shed calculation results
   * @param done non-null set of completed item keys
   * @return immutable list of cost-optimization checklist items
   */
  private static List<ChecklistItemDto> buildCostTips(
      ShedParameters params, ShedCalculationResult calc, Set<String> done) {
    List<ChecklistItemDto> items = new ArrayList<>();
    items.add(
        new ChecklistItemDto(
            "cost_timber_merchant",
            CAT_COST,
            "Quote a local independent timber merchant",
            "Independent UK merchants typically undercut retail DIY superstores by 20–35% on C24"
                + " carcassing and OSB3 sheets and bundle delivery together.",
            false,
            done.contains("cost_timber_merchant")));

    int totalOffcutNoggins =
        calc.floorTimberPlan().nogginsFromOffcuts()
            + calc.wallTimberPlan().nogginsFromOffcuts()
            + calc.roofTimberPlan().nogginsFromOffcuts();
    items.add(
        new ChecklistItemDto(
            "cost_offcut_stock",
            CAT_COST,
            "Order to the optimised stock plan & reuse offcuts",
            String.format(
                Locale.ROOT,
                "Wall framing stock plan: %s. Cut %d noggins directly from leftover framing"
                    + " offcuts to avoid buying extra timber lengths.",
                calc.wallTimberPlan().formatStockSummary(),
                totalOffcutNoggins),
            false,
            done.contains("cost_offcut_stock")));

    items.add(
        new ChecklistItemDto(
            "cost_bulk_bags",
            CAT_COST,
            "Buy bulk bags & combine sheet deliveries",
            "850kg dumpy bags of MOT Type 1, sharp sand, or gravel cost significantly less per"
                + " tonne than 25kg retail bags. Combine aggregates and timber deliveries where"
                + " possible.",
            false,
            done.contains("cost_bulk_bags")));

    items.add(
        new ChecklistItemDto(
            "cost_end_grain_preserver",
            CAT_COST,
            "Seal every cut end with preservative",
            "A ~£15 tin of cut-end preservative brushed onto treated timber cuts prevents early"
                + " rot and avoids costly framing replacement years down the line.",
            false,
            done.contains("cost_end_grain_preserver")));

    if (params.studSpacingMm() == ShedParameters.DEFAULT_STUD_SPACING_MM) {
      items.add(
          new ChecklistItemDto(
              "cost_600mm_centres",
              CAT_COST,
              "Consider 600mm centres for light storage",
              "Switching from 400mm to 600mm stud/joist centres can trim framing timber by ~15–20%"
                  + " for light garden storage (within UK C24 span limits).",
              false,
              done.contains("cost_600mm_centres")));
    }

    if (!params.isSolidBase()) {
      items.add(
          new ChecklistItemDto(
              "cost_floor_support_tradeoff",
              CAT_COST,
              "Compare floor joist depth vs ground support count",
              String.format(
                  Locale.ROOT,
                  "Option A (%s): %d supports with %s joists. Option B (%s): %d supports with %s"
                      + " joists. Price timber vs supports locally to pick the best value.",
                  calc.deeperTimberOption().label(),
                  calc.deeperTimberOption().totalSupports(),
                  calc.deeperTimberOption().section().displayLabel(),
                  calc.moreSupportsOption().label(),
                  calc.moreSupportsOption().totalSupports(),
                  calc.moreSupportsOption().section().displayLabel()),
              false,
              done.contains("cost_floor_support_tradeoff")));
    }

    String lowerRoof = UkPlanningInputs.normalizeAsciiLower(params.roofingMaterial());
    if (ROOF_FELT.equals(lowerRoof)) {
      items.add(
          new ChecklistItemDto(
              "cost_epdm_vs_felt",
              CAT_COST,
              "Weigh EPDM lifecycle cost vs standard felt",
              "Mineral felt is cheapest upfront but often needs replacing every 5–8 years, whereas"
                  + " single-piece EPDM commonly lasts 30–50 years.",
              false,
              done.contains("cost_epdm_vs_felt")));
    }

    String lowerClad = UkPlanningInputs.normalizeAsciiLower(params.cladding());
    if (lowerClad.contains("tongue")
        || lowerClad.contains("log")
        || lowerClad.contains("shiplap")) {
      items.add(
          new ChecklistItemDto(
              "cost_feather_edge",
              CAT_COST,
              "Feather-edge board budget alternative",
              "Pressure-treated feather-edge cladding is typically 25–35% cheaper per m2 than"
                  + " tongue-and-groove or log cladding while shedding rain well.",
              false,
              done.contains("cost_feather_edge")));
    }

    if (calc.floorAreaM2() >= TOOL_HIRE_AREA_THRESHOLD_M2) {
      items.add(
          new ChecklistItemDto(
              "cost_weekend_tool_hire",
              CAT_COST,
              "Use weekend tool hire for larger builds",
              String.format(
                  Locale.ROOT,
                  "For a %.1f m2 build, hiring a whacker plate, mixer, or framing nailer for the"
                      + " weekend beats buying specialist tools outright.",
                  calc.floorAreaM2()),
              false,
              done.contains("cost_weekend_tool_hire")));
    }

    return List.copyOf(items);
  }
}
