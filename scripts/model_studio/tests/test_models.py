"""Automated unit tests for model_studio UV packing, hierarchies, and Java emission."""

import os
import math
import sys
import unittest

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
if REPO_ROOT not in sys.path:
    sys.path.insert(0, REPO_ROOT)

from scripts.model_studio.java_emitter import emit_java_model
from scripts.model_studio.model_defs import build_all_models
from scripts.model_studio.uv_packer import pack_model_uvs


class TestModelStudio(unittest.TestCase):
    def test_grounded_models_have_no_orbiting_parts(self):
        # Flying entities may gain a proven-clear orbit in future; every other
        # model must keep rank and phase ornaments mounted to its anatomy.
        flying = {"purifier_drone", "spore_glider"}
        orbit_roles = {"orbit_ring_a", "orbit_ring_b", "orbit_orb"}

        def walk(parts):
            for part in parts:
                yield part
                yield from walk(part.children)

        for model in build_all_models():
            if model.registry_id not in flying:
                offenders = [p.name for p in walk(model.parts) if p.anim_role in orbit_roles]
                self.assertEqual([], offenders, model.registry_id)

    def test_warden_and_architect_elite_backpieces_clear_head(self):
        models = {m.registry_id: m for m in build_all_models()}
        for registry, name in (("colony_warden", "elite_halo"), ("spore_architect", "elite_satellite"), ("root_keeper", "elite_root_halo")):
            torso = next(p for p in models[registry].parts if p.name == "torso")
            head = next(p for p in torso.children if p.name == "head")
            piece = next(p for p in torso.children if p.name == name)
            self.assertIsNone(piece.anim_role)
            # The enclosing sphere covers all head yaw and pitch combinations.
            radius = max(math.sqrt(x*x + y*y + z*z)
                         for c in head.cubes
                         for x in (c.origin[0], c.origin[0] + c.size[0])
                         for y in (c.origin[1], c.origin[1] + c.size[1])
                         for z in (c.origin[2], c.origin[2] + c.size[2]))
            head_bottom = head.pivot[1] + radius
            self.assertGreater(min(piece.pivot[1] + c.origin[1] for c in piece.cubes), head_bottom)

    def test_arachnid_leg_ik_uses_mirrored_rest_and_motion(self):
        models = {m.registry_id: m for m in build_all_models()}
        for species, right, left, bend in (("acid_spitter", "legR1Tibia", "legL1Tibia", "1.35"), ("apex_matriarch", "mLegR1Tibia", "mLegL1Tibia", "1.35"), ("mycelial_chimera", "cLegFrTibia", "cLegFlTibia", "1.35")):
            model = models[species]
            pack_model_uvs(model)
            java = emit_java_model(model)
            self.assertIn("private static final float IK_REST_BEND = ModelAnimationMath.solveFabrikChainAngles(6.2F, -1.5F", java)
            self.assertIn(f"this.{right}.zRot = -{bend}F - (fabrik_{right}[1] - IK_REST_BEND)", java)
            self.assertIn(f"this.{left}.zRot = {bend}F + (fabrik_{left}[1] - IK_REST_BEND)", java)
            self.assertNotIn("idleFlex_", java)

    def test_arachnid_step_lifts_feet_with_mirrored_coxae(self):
        models = {m.registry_id: m for m in build_all_models()}
        for species, prefix, right, left in (("acid_spitter", "leg_", "legR1", "legL1"),
                                              ("apex_matriarch", "m_leg_", "mLegR1", "mLegL1"),
                                              ("mycelial_chimera", "c_leg_", "cLegFr", "cLegFl")):
            model = models[species]
            pack_model_uvs(model)
            java = emit_java_model(model)
            self.assertIn(f"this.{right}.zRot = 0.22F + Math.max", java)
            self.assertIn(f"this.{left}.zRot = -0.22F - Math.max", java)
            for leg in (p for p in model.parts if p.name.startswith(prefix)):
                tibia = leg.children[0]
                claw = next(c for c in tibia.cubes if c.name.endswith("_claw"))
                outer_x = claw.origin[0] if leg.pivot[0] < 0 else claw.origin[0] + claw.size[0]
                def foot_y(hip):
                    return (leg.pivot[1] + tibia.pivot[0] * math.sin(hip)
                            + outer_x * math.sin(hip + tibia.rotation[2])
                            + (claw.origin[1] + claw.size[1]) * math.cos(hip + tibia.rotation[2]))
                lifted = leg.rotation[2] + (0.1 if leg.pivot[0] < 0 else -0.1)
                self.assertLess(foot_y(lifted), foot_y(leg.rotation[2]), leg.name)

    def test_drone_rotor_sweep_clears_chassis(self):
        drone = next(m for m in build_all_models() if m.registry_id == "purifier_drone")
        chassis = next(p for p in drone.parts if p.name == "chassis")
        rotors = [p for p in chassis.children if p.name in ("rotor_r", "rotor_l")]
        self.assertEqual(2, len(rotors))
        for rotor in rotors:
            support = next(c for c in rotor.cubes if c.name.startswith("arm_strut_"))
            boom = next(c for c in chassis.cubes if c.name == "chassis_boom_" + rotor.name[-1])
            self.assertLessEqual(rotor.pivot[1] + support.origin[1], boom.origin[1] + boom.size[1])
            self.assertGreaterEqual(rotor.pivot[1] + support.origin[1] + support.size[1], boom.origin[1])
            for i in (0, 2):
                self.assertLessEqual(rotor.pivot[i] + support.origin[i], boom.origin[i] + boom.size[i])
                self.assertGreaterEqual(rotor.pivot[i] + support.origin[i] + support.size[i], boom.origin[i])
            for blade in (c for c in rotor.cubes if c.name.startswith("blade_")):
                y0 = rotor.pivot[1] + blade.origin[1]
                y1 = y0 + blade.size[1]
                radius = max(math.hypot(x, z) for x in (blade.origin[0], blade.origin[0] + blade.size[0])
                             for z in (blade.origin[2], blade.origin[2] + blade.size[2]))
                for fixed in chassis.cubes:
                    if min(y1, fixed.origin[1] + fixed.size[1]) <= max(y0, fixed.origin[1]):
                        continue
                    dx = max(0.0, fixed.origin[0] - rotor.pivot[0], rotor.pivot[0] - fixed.origin[0] - fixed.size[0])
                    dz = max(0.0, fixed.origin[2] - rotor.pivot[2], rotor.pivot[2] - fixed.origin[2] - fixed.size[2])
                    self.assertGreaterEqual(math.hypot(dx, dz), radius, f"{blade.name} can cross {fixed.name}")

    def test_matriarch_feet_align_in_rest_pose(self):
        model = next(m for m in build_all_models() if m.registry_id == "apex_matriarch")
        legs = [p for p in model.parts if p.name.startswith("m_leg_")]
        self.assertEqual(8, len(legs))
        heights = []
        for leg in legs:
            tibia = leg.children[0]
            claw = next(c for c in tibia.cubes if c.name.endswith("_claw"))
            outer_x = claw.origin[0] if leg.pivot[0] < 0 else claw.origin[0] + claw.size[0]
            total_z = leg.rotation[2] + tibia.rotation[2]
            height = (leg.pivot[1] + tibia.pivot[0] * math.sin(leg.rotation[2])
                      + outer_x * math.sin(total_z)
                      + (claw.origin[1] + claw.size[1]) * math.cos(total_z))
            self.assertGreaterEqual(height, 23.5, leg.name)
            self.assertLessEqual(height, 24.5, leg.name)
            heights.append(height)
        self.assertLess(max(heights) - min(heights), 0.01)

    def test_chimera_feet_reach_ground_in_rest_pose(self):
        model = next(m for m in build_all_models() if m.registry_id == "mycelial_chimera")
        legs = [p for p in model.parts if p.name.startswith("c_leg_")]
        self.assertEqual(4, len(legs))
        for leg in legs:
            tibia = leg.children[0]
            claw = next(c for c in tibia.cubes if c.name.endswith("_claw"))
            # Lower edge at the outer end, transformed by both Z rotations.
            outer_x = claw.origin[0] if leg.pivot[0] < 0 else claw.origin[0] + claw.size[0]
            total_z = leg.rotation[2] + tibia.rotation[2]
            ground_y = (leg.pivot[1] + tibia.pivot[0] * math.sin(leg.rotation[2])
                        + outer_x * math.sin(total_z)
                        + (claw.origin[1] + claw.size[1]) * math.cos(total_z))
            self.assertGreaterEqual(ground_y, 23.0, leg.name)
            self.assertLessEqual(ground_y, 25.0, leg.name)

    def test_arachnid_legs_fan_monotonically_without_crossing_and_touch_ground(self):
        models = {m.registry_id: m for m in build_all_models()}
        specs = (
            ("acid_spitter", ("leg_r1", "leg_r2", "leg_r3"), ("leg_l1", "leg_l2", "leg_l3")),
            ("mycelial_chimera", ("c_leg_fr", "c_leg_br"), ("c_leg_fl", "c_leg_bl")),
            ("apex_matriarch", ("m_leg_r1", "m_leg_r2", "m_leg_r3", "m_leg_r4"), ("m_leg_l1", "m_leg_l2", "m_leg_l3", "m_leg_l4")),
        )
        for species, right_names, left_names in specs:
            by_name = {p.name: p for p in models[species].parts}
            for side_names in (right_names, left_names):
                tip_zs = []
                for lname in side_names:
                    leg = by_name[lname]
                    tibia = leg.children[0]
                    coxa_cubes = {c.name for c in leg.cubes}
                    tibia_cubes = {c.name for c in tibia.cubes}
                    self.assertIn(f"{lname}_trochanter", coxa_cubes)
                    self.assertIn(f"{lname}_femur_crest", coxa_cubes)
                    self.assertIn(f"{lname}_patella", tibia_cubes)
                    self.assertIn(f"{lname}_tibia_spur", tibia_cubes)
                    claw = next(c for c in tibia.cubes if c.name == f"{lname}_claw")
                    outer_x = claw.origin[0] if leg.pivot[0] < 0 else claw.origin[0] + claw.size[0]
                    tz = leg.rotation[2] + tibia.rotation[2]
                    r_horiz = (
                        tibia.pivot[0] * math.cos(leg.rotation[2])
                        + outer_x * math.cos(tz)
                        - (claw.origin[1] + claw.size[1]) * math.sin(tz)
                    )
                    y_mc = (
                        leg.pivot[1]
                        + tibia.pivot[0] * math.sin(leg.rotation[2])
                        + outer_x * math.sin(tz)
                        + (claw.origin[1] + claw.size[1]) * math.cos(tz)
                    )
                    tip_z = leg.pivot[2] - r_horiz * math.sin(leg.rotation[1])
                    self.assertGreaterEqual(y_mc, 23.7, f"{species}.{lname} y={y_mc}")
                    self.assertLessEqual(y_mc, 24.2, f"{species}.{lname} y={y_mc}")
                    tip_zs.append(tip_z)
                for earlier, later in zip(tip_zs, tip_zs[1:]):
                    self.assertLess(earlier, later, f"{species} legs crossed or bunched: {tip_zs}")

    def test_burrower_drill_clears_stationary_side_drills(self):
        burrower = next(m for m in build_all_models() if m.registry_id == "burrower")
        body = next(p for p in burrower.parts if p.name == "body")
        drill = next(p for p in body.children if p.name == "drill_head")
        sides = next(p for p in body.children if p.name == "mutated_side_drills")
        axle = next(c for c in body.cubes if c.name == "drill_axle")
        self.assertAlmostEqual(drill.pivot[2], axle.origin[2])
        hull = next(c for c in body.cubes if c.name == "body")
        self.assertAlmostEqual(axle.origin[2] + axle.size[2], hull.origin[2])
        # A spinning rectangle stays inside the circle through its furthest
        # corner. For every overlapping z interval, side pieces must clear it.
        rotating = [(c, drill.pivot) for c in drill.cubes]
        for child in drill.children:
            rotating += [(c, tuple(drill.pivot[i] + child.pivot[i] for i in range(3))) for c in child.cubes]
        for moving, pivot in rotating:
            z0, z1 = pivot[2] + moving.origin[2], pivot[2] + moving.origin[2] + moving.size[2]
            # Every rotating element must stay in front of the fixed body;
            # the axle meets the drill only at its rear face.
            for fixed in body.cubes:
                self.assertLessEqual(z1, fixed.origin[2], f"{moving.name} crosses {fixed.name}")
            radius = max(math.hypot(x, y) for x in (moving.origin[0] + pivot[0], moving.origin[0] + pivot[0] + moving.size[0])
                         for y in (moving.origin[1] + pivot[1], moving.origin[1] + pivot[1] + moving.size[1]))
            for fixed in sides.cubes:
                fz0 = sides.pivot[2] + fixed.origin[2]
                fz1 = fz0 + fixed.size[2]
                if min(z1, fz1) <= max(z0, fz0):
                    continue
                x0 = sides.pivot[0] + fixed.origin[0]
                x1 = x0 + fixed.size[0]
                self.assertTrue(x0 >= radius or x1 <= -radius, f"{moving.name} intersects {fixed.name} during rotation")

    def test_mimic_elite_crown_follows_head(self):
        mimic = next(m for m in build_all_models() if m.registry_id == "synaptic_mimic")
        body = next(p for p in mimic.parts if p.name == "body")
        head = next(p for p in body.children if p.name == "head")
        crown = next(p for p in head.children if p.name == "elite_echo_halo")
        self.assertEqual("ELITE", crown.rank_min)
        self.assertIsNone(crown.anim_role)
        self.assertFalse(any(p.name == "elite_echo_halo" for p in body.children))
        head_box = next(c for c in head.cubes if c.name == "head")
        for pylon in (c for c in crown.cubes if c.name.startswith("echo_pylon_")):
            self.assertTrue(all(head_box.origin[i] <= crown.pivot[i] + pylon.origin[i] + pylon.size[i]
                                and crown.pivot[i] + pylon.origin[i] <= head_box.origin[i] + head_box.size[i]
                                for i in range(3)), pylon.name)

    def test_warden_banner_wings_touch_crossbar(self):
        warden = next(m for m in build_all_models() if m.registry_id == "colony_warden")
        torso = next(p for p in warden.parts if p.name == "torso")
        cubes = {c.name: c for c in torso.cubes}
        crossbar = cubes["banner_crossbar"]
        for name in ("banner_wing_r", "banner_wing_l"):
            wing = cubes[name]
            self.assertTrue(all(crossbar.origin[i] <= wing.origin[i] + wing.size[i]
                                and wing.origin[i] <= crossbar.origin[i] + crossbar.size[i]
                                for i in range(3)), name)

    def test_replaced_backpieces_touch_anatomy(self):
        models = {m.registry_id: m for m in build_all_models()}
        for registry, name in (("colony_warden", "elite_halo"),
                               ("spore_architect", "elite_satellite"),
                               ("root_keeper", "elite_root_halo")):
            torso = next(p for p in models[registry].parts if p.name == "torso")
            piece = next(p for p in torso.children if p.name == name)
            def touching(a, b):
                return all(a.origin[i] <= piece.pivot[i] + b.origin[i] + b.size[i]
                           and piece.pivot[i] + b.origin[i] <= a.origin[i] + a.size[i]
                           for i in range(3))
            self.assertTrue(any(touching(a, b) for a in torso.cubes for b in piece.cubes), registry)

    def test_root_keeper_elite_crest_clears_head(self):
        keeper = next(m for m in build_all_models() if m.registry_id == "root_keeper")
        torso = next(p for p in keeper.parts if p.name == "torso")
        halo = next(p for p in torso.children if p.name == "elite_root_halo")
        head = next(p for p in torso.children if p.name == "head")
        head_back = head.pivot[2] + max(math.hypot(x, z)
                                       for c in head.cubes
                                       for x in (c.origin[0], c.origin[0] + c.size[0])
                                       for z in (c.origin[2], c.origin[2] + c.size[2]))
        self.assertIsNone(halo.anim_role)
        self.assertGreater(min(halo.pivot[2] + c.origin[2] for c in halo.cubes), head_back)

    def test_root_keeper_antlers_are_attached_to_head_crown(self):
        keeper = next(m for m in build_all_models() if m.registry_id == "root_keeper")
        torso = next(p for p in keeper.parts if p.name == "torso")
        head = next(p for p in torso.children if p.name == "head")
        crown = next(c for c in head.cubes if c.name == "amber_crown")
        antlers = next(p for p in head.children if p.name == "elite_antler_crown")
        self.assertEqual(antlers.rank_min, "ELITE")
        parts = {c.name: c for c in antlers.cubes}
        def touches(a, a_pivot, b, b_pivot):
            return all(a_pivot[i] + a.origin[i] <= b_pivot[i] + b.origin[i] + b.size[i]
                       and b_pivot[i] + b.origin[i] <= a_pivot[i] + a.origin[i] + a.size[i]
                       for i in range(3))
        for side in ("r", "l"):
            root = parts["antler_root_" + side]
            self.assertTrue(touches(root, antlers.pivot, crown, (0, 0, 0)))
            self.assertTrue(touches(root, antlers.pivot, parts["antler_spike_" + side], antlers.pivot))

    def test_mimic_mutated_fins_attach_to_dorsal_spine(self):
        mimic = next(m for m in build_all_models() if m.registry_id == "synaptic_mimic")
        body = next(p for p in mimic.parts if p.name == "body")
        spine = next(c for c in body.cubes if c.name == "dorsal_spine")
        fins = next(p for p in body.children if p.name == "mutated_echo_fins")
        self.assertEqual(fins.rank_min, "MUTATED")
        cubes = {c.name: c for c in fins.cubes}
        def touches(a, ap, b, bp):
            return all(ap[i] + a.origin[i] <= bp[i] + b.origin[i] + b.size[i]
                       and bp[i] + b.origin[i] <= ap[i] + a.origin[i] + a.size[i]
                       for i in range(3))
        for side in ("r", "l"):
            root = cubes["m_fin_root_" + side]
            self.assertTrue(touches(root, fins.pivot, spine, (0, 0, 0)))
            self.assertTrue(touches(root, fins.pivot, cubes["m_fin_" + side], fins.pivot))

    def test_behemoth_phase_two_ridges_are_attached_and_phase_gated(self):
        model = next(m for m in build_all_models() if m.registry_id == "spore_behemoth")
        torso = next(p for p in model.parts if p.name == "torso")
        body = next(c for c in torso.cubes if c.name == "torso")
        ridges = next(p for p in torso.children if p.name == "phase2_thorax_ridges")
        lower_bar = next(c for c in torso.cubes if c.name == "behemoth_spine_plate_c")
        spine = next(c for c in torso.cubes if c.name == "dorsal_ridge_2")
        self.assertGreater(lower_bar.origin[2] + lower_bar.size[2], spine.origin[2] + spine.size[2])
        self.assertEqual(ridges.phase_min, 2)
        self.assertIsNone(ridges.rank_min)
        cubes = {c.name: c for c in ridges.cubes}
        for side in ("r", "l"):
            root = cubes["phase2_ridge_" + side]
            tip = cubes["phase2_ridge_glow_" + side]
            hunch = next(c for c in torso.cubes if c.name == "behemoth_hunch")
            self.assertGreater(root.origin[2] + root.size[2], hunch.origin[2] + hunch.size[2])
            arm = next(p for p in torso.children if p.name == "arm_" + side)
            # The arms only rotate around X; separate their X envelopes for
            # the complete swing, including the shoulder and upper arm.
            def check_arm_part(part, parent_x):
                self.assertEqual(part.rotation[1:], (0.0, 0.0), part.name)
                self.assertIn(part.anim_role, ("smash_arm", "biped_arm_l", "forearm", "piston_pump", None))
                part_x = parent_x + part.pivot[0]
                for arm_cube in part.cubes:
                    arm_low = part_x + arm_cube.origin[0]
                    arm_high = arm_low + arm_cube.size[0]
                    for ridge_cube in (root, tip):
                        self.assertTrue(ridge_cube.origin[0] + ridge_cube.size[0] <= arm_low
                                        or arm_high <= ridge_cube.origin[0],
                                        (side, ridge_cube.name, arm_cube.name))
                for child in part.children:
                    check_arm_part(child, part_x)
            check_arm_part(arm, 0)
            for i in range(3):
                self.assertLessEqual(root.origin[i], body.origin[i] + body.size[i])
                self.assertLessEqual(body.origin[i], root.origin[i] + root.size[i])
                self.assertLessEqual(root.origin[i], tip.origin[i] + tip.size[i])
                self.assertLessEqual(tip.origin[i], root.origin[i] + root.size[i])
        pack_model_uvs(model)
        java = emit_java_model(model)
        self.assertIn("bossPhase = behemoth.getBehemothPhase();", java)
        self.assertIn("this.phase2ThoraxRidges.visible = bossPhase >= 2;", java)

    def test_hive_core_model_reads_synced_phase_on_client(self):
        model = next(m for m in build_all_models() if m.registry_id == "hive_core")
        pack_model_uvs(model)
        java = emit_java_model(model)
        self.assertIn("bossPhase = hiveBoss.getBossPhase();", java)
        self.assertNotIn("hiveBoss.isShieldedPhaseTwo()", java)
        self.assertIn("bossPhase == 2 && hiveShield.getSyncedRemainingAnchors() > 0;", java)
        self.assertIn("this.phase2BastionRing.visible = bossPhase >= 2;", java)
        self.assertIn("this.phase3OvermindCrown.visible = bossPhase >= 3;", java)
        self.assertIn("this.phase3PrismWingsR.visible = bossPhase >= 3;", java)
        self.assertIn("bossPhase >= 3 ? 0.24F", java)

    def test_bosses_grow_monumentally_across_phases(self):
        from scripts.model_studio.metrics import model_metrics

        models = {m.registry_id: m for m in build_all_models()}
        for boss_id in ("spore_behemoth", "hive_core", "apex_matriarch"):
            metrics = model_metrics(models[boss_id])
            self.assertGreater(
                metrics["full_height_px"],
                metrics["base_height_px"],
                f"{boss_id} should grow taller in its later phases",
            )
            if boss_id in ("hive_core", "apex_matriarch"):
                self.assertGreater(
                    metrics["phase3_cube_count"],
                    metrics["phase2_cube_count"],
                    f"{boss_id} phase 3 should have strictly more cubes than phase 2",
                )

    def test_symbiont_rank_crests_follow_head_and_progression(self):
        model = next(m for m in build_all_models() if m.registry_id == "colony_symbiont")
        body = next(p for p in model.parts if p.name == "body")
        head = next(p for p in body.children if p.name == "head")
        adept = next(p for p in head.children if p.name == "adept_crest")
        sovereign = next(p for p in head.children if p.name == "sovereign_crest")
        self.assertEqual(adept.rank_min, "MUTATED")
        self.assertEqual(sovereign.rank_min, "ELITE")
        head_box = next(c for c in head.cubes if c.name == "head")
        for side in ("r", "l"):
            root = next(c for c in adept.cubes if c.name == "adept_crest_" + side)
            tip = next(c for c in sovereign.cubes if c.name == "sovereign_crest_" + side)
            for i in range(3):
                self.assertLessEqual(adept.pivot[i] + root.origin[i], head_box.origin[i] + head_box.size[i])
                self.assertLessEqual(head_box.origin[i], adept.pivot[i] + root.origin[i] + root.size[i])
                self.assertLessEqual(root.origin[i], tip.origin[i] + tip.size[i])
                self.assertLessEqual(tip.origin[i], root.origin[i] + root.size[i])
        pack_model_uvs(model)
        java = emit_java_model(model)
        self.assertIn("symbiont.getRank()", java)
        self.assertIn("SymbiontRank.ADEPT.index()", java)
        self.assertIn("SymbiontRank.SOVEREIGN", java)

    def test_stalker_elite_central_blades_attach_to_torso(self):
        stalker = next(m for m in build_all_models() if m.registry_id == "mycelial_stalker")
        torso = next(p for p in stalker.parts if p.name == "torso")
        torso_box = next(c for c in torso.cubes if c.name == "torso")
        blades = next(p for p in torso.children if p.name == "elite_dorsal_blades")
        self.assertEqual(blades.rank_min, "ELITE")
        cubes = {c.name: c for c in blades.cubes}
        def touches(a, ap, b, bp):
            return all(ap[i] + a.origin[i] <= bp[i] + b.origin[i] + b.size[i]
                       and bp[i] + b.origin[i] <= ap[i] + a.origin[i] + a.size[i]
                       for i in range(3))
        for side in ("r", "l"):
            root = cubes["d_blade_root_" + side]
            self.assertTrue(touches(root, blades.pivot, torso_box, (0, 0, 0)))
            self.assertTrue(touches(root, blades.pivot, cubes["d_blade_c_" + side], blades.pivot))

    def test_weaver_elite_crown_roots_attach_to_head(self):
        weaver = next(m for m in build_all_models() if m.registry_id == "synapse_weaver")
        body = next(p for p in weaver.parts if p.name == "body")
        head = next(p for p in body.children if p.name == "head")
        head_box = next(c for c in head.cubes if c.name == "head")
        crown = next(p for p in head.children if p.name == "elite_crown")
        self.assertEqual(crown.rank_min, "ELITE")
        cubes = {c.name: c for c in crown.cubes}
        for side in ("f", "r", "l"):
            root = cubes["crown_root_" + side]
            spike = cubes["crown_" + side]
            for i in range(3):
                self.assertLessEqual(crown.pivot[i] + root.origin[i], head_box.origin[i] + head_box.size[i])
                self.assertLessEqual(head_box.origin[i], crown.pivot[i] + root.origin[i] + root.size[i])
                self.assertLessEqual(root.origin[i], spike.origin[i] + spike.size[i])
                self.assertLessEqual(spike.origin[i], root.origin[i] + root.size[i])

    def test_architect_elite_crown_spikes_touch_head(self):
        architect = next(m for m in build_all_models() if m.registry_id == "spore_architect")
        torso = next(p for p in architect.parts if p.name == "torso")
        head = next(p for p in torso.children if p.name == "head")
        head_box = next(c for c in head.cubes if c.name == "head")
        crown = next(p for p in head.children if p.name == "elite_crown")
        self.assertEqual(crown.rank_min, "ELITE")
        for spike in crown.cubes:
            for i in range(3):
                self.assertLessEqual(crown.pivot[i] + spike.origin[i], head_box.origin[i] + head_box.size[i])
                self.assertLessEqual(head_box.origin[i], crown.pivot[i] + spike.origin[i] + spike.size[i])

    def test_chimera_tail_barbs_pivot_on_torso_without_genes(self):
        chimera = next(m for m in build_all_models() if m.registry_id == "mycelial_chimera")
        body = next(p for p in chimera.parts if p.name == "body")
        torso = next(c for c in body.cubes if c.name == "chimera_torso")
        barbs = next(p for p in body.children if p.name == "mutated_tail_barbs")
        self.assertEqual(barbs.rank_min, "MUTATED")
        self.assertIsNone(barbs.gene_match)
        self.assertEqual(barbs.anim_role, "tail_chain")
        # The moving pivot lies within the torso's rear face and inside the
        # first barb, so both stay connected throughout its rotation.
        for i in (0, 1):
            self.assertLessEqual(torso.origin[i], barbs.pivot[i])
            self.assertLessEqual(barbs.pivot[i], torso.origin[i] + torso.size[i])
        self.assertEqual(barbs.pivot[2], torso.origin[2] + torso.size[2])
        root = next(c for c in barbs.cubes if c.name == "mutated_tail_barb_1")
        tip = next(c for c in barbs.cubes if c.name == "mutated_tail_barb_2")
        for i in range(3):
            self.assertLessEqual(root.origin[i], 0)
            self.assertGreaterEqual(root.origin[i] + root.size[i], 0)
            self.assertLessEqual(root.origin[i], tip.origin[i] + tip.size[i])
            self.assertLessEqual(tip.origin[i], root.origin[i] + root.size[i])

    def test_chimera_mutated_horns_attach_without_optional_genes(self):
        chimera = next(m for m in build_all_models() if m.registry_id == "mycelial_chimera")
        body = next(p for p in chimera.parts if p.name == "body")
        torso = next(c for c in body.cubes if c.name == "chimera_torso")
        horns = next(p for p in body.children if p.name == "mutated_chimera_horns")
        self.assertEqual(horns.rank_min, "MUTATED")
        self.assertIsNone(horns.gene_match)
        cubes = {c.name: c for c in horns.cubes}
        def touches(a, ap, b, bp):
            return all(ap[i] + a.origin[i] <= bp[i] + b.origin[i] + b.size[i]
                       and bp[i] + b.origin[i] <= ap[i] + a.origin[i] + a.size[i]
                       for i in range(3))
        for side in ("r", "l"):
            root = cubes["c_horn_root_" + side]
            horn = cubes["c_horn_" + side]
            outer = cubes["c_horn_" + side + "_2"]
            self.assertTrue(touches(root, horns.pivot, torso, (0, 0, 0)))
            self.assertTrue(touches(root, horns.pivot, horn, horns.pivot))
            self.assertTrue(touches(horn, horns.pivot, outer, horns.pivot))

    def test_chimera_mutated_horns_clear_head_yaw(self):
        chimera = next(m for m in build_all_models() if m.registry_id == "mycelial_chimera")
        body = next(p for p in chimera.parts if p.name == "body")
        head = next(p for p in body.children if p.name == "head")
        horns = next(p for p in body.children if p.name == "mutated_chimera_horns")
        head_cube = next(c for c in head.cubes if c.name == "chimera_head")
        # For yaw in [-90, 90], the rear-most point is a side of this
        # head box: its local z coordinates are non-positive.
        self.assertLessEqual(head_cube.origin[2] + head_cube.size[2], 0)
        rear_extent = max(abs(head_cube.origin[0]), abs(head_cube.origin[0] + head_cube.size[0]))
        head_rear = head.pivot[2] + rear_extent
        for cube in horns.cubes:
            self.assertGreater(horns.pivot[2] + cube.origin[2], head_rear, cube.name)

    def test_chimera_head_clears_gene_modules_and_crest_is_supported(self):
        import math
        chimera = next(m for m in build_all_models() if m.registry_id == "mycelial_chimera")
        body = next(p for p in chimera.parts if p.name == "body")
        head = next(p for p in body.children if p.name == "head")
        torso = next(c for c in body.cubes if c.name == "chimera_torso")
        crest = next(p for p in body.children if p.name == "gene_crest")
        shell = next(p for p in body.children if p.name == "gene_carapace")
        # Conservative rear envelope for yaw in +/-90 and pitch in +/-45 degrees.
        # All head cubes lie in front of the pivot (z <= 0).
        for cube in head.cubes:
            self.assertLessEqual(cube.origin[2] + cube.size[2], 0)
            x = max(abs(cube.origin[0]), abs(cube.origin[0] + cube.size[0]))
            y = max(abs(cube.origin[1]), abs(cube.origin[1] + cube.size[1]))
            rear = head.pivot[2] + math.hypot(x, y * math.sin(math.pi / 4))
            for part in (crest, shell):
                for piece in part.cubes:
                    self.assertGreater(part.pivot[2] + piece.origin[2], rear, piece.name)
        root = next(c for c in crest.cubes if c.name == "arcane_crest_root")
        tip = next(c for c in crest.cubes if c.name == "arcane_crest")
        def touches(a, ap, b, bp):
            return all(ap[i] + a.origin[i] <= bp[i] + b.origin[i] + b.size[i]
                       and bp[i] + b.origin[i] <= ap[i] + a.origin[i] + a.size[i]
                       for i in range(3))
        self.assertTrue(touches(root, crest.pivot, tip, crest.pivot))
        self.assertTrue(touches(root, crest.pivot, torso, (0, 0, 0)))
        self.assertTrue(touches(shell.cubes[0], shell.pivot, torso, (0, 0, 0)))
        crown = next(p for p in body.children if p.name == "elite_chimera_crown")
        crest_tip = next(c for c in crest.cubes if c.name == "arcane_crest")
        for spike in crown.cubes:
            if spike.name.startswith("c_crown_spike"):
                self.assertGreaterEqual(crest.pivot[2] + crest_tip.origin[2],
                                        crown.pivot[2] + spike.origin[2] + spike.size[2])
        halo = next(c for c in crown.cubes if c.name == "c_elite_halo")
        shell_top = shell.pivot[1] + shell.cubes[0].origin[1]
        self.assertLess(crown.pivot[1] + halo.origin[1], shell_top)
        self.assertGreater(crown.pivot[1] + halo.origin[1] + halo.size[1], shell_top)

    def test_chimera_crest_clears_animated_stinger_samples(self):
        import math
        import numpy as np
        chimera = next(m for m in build_all_models() if m.registry_id == "mycelial_chimera")
        body = next(p for p in chimera.parts if p.name == "body")
        crest = next(p for p in body.children if p.name == "gene_crest")
        stinger = next(p for p in body.children if p.name == "gene_stinger")
        self.assertEqual(stinger.anim_role, "tail_chain")
        # Sample the current tail animation's bounded X/Y rotations, including
        # the spring contribution; this is not a continuous collision proof.
        identity = np.eye(3)
        for pitch in np.linspace(-0.32, 0.32, 9):
            for yaw in np.linspace(-0.22, 0.22, 7):
                cx, sx = math.cos(pitch), math.sin(pitch)
                cy, sy = math.cos(yaw), math.sin(yaw)
                rotation = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
                axes = [*rotation.T, *identity, *[np.cross(a, b) for a in rotation.T for b in identity]]
                for animated in stinger.cubes:
                    ah = np.array(animated.size) / 2
                    ac = np.array(stinger.pivot) + rotation @ (np.array(animated.origin) + ah)
                    for fixed in crest.cubes:
                        bh = np.array(fixed.size) / 2
                        bc = np.array(crest.pivot) + np.array(fixed.origin) + bh
                        separated = any(abs((bc - ac) @ axis) >=
                                        sum(ah * abs(rotation.T @ axis)) + sum(bh * abs(axis)) - 1e-7
                                        for axis in axes if np.linalg.norm(axis) > 1e-8)
                        self.assertTrue(separated, (pitch, yaw, animated.name, fixed.name))

    def test_carrier_greaves_cover_leg_without_coplanar_rear_face(self):
        carrier = next(m for m in build_all_models() if m.registry_id == "goliath_carrier")
        for name in ("leg_fl", "leg_fr", "leg_bl", "leg_br"):
            leg = next(p for p in carrier.parts if p.name == name)
            shaft = next(c for c in leg.cubes if c.name == name)
            greave = next(c for c in leg.cubes if c.name == "greave_" + name[-2:])
            self.assertLess(greave.origin[2], shaft.origin[2])
            self.assertGreater(greave.origin[2] + greave.size[2], shaft.origin[2] + shaft.size[2])
            self.assertLess(greave.origin[0], shaft.origin[0])
            self.assertGreater(greave.origin[0] + greave.size[0], shaft.origin[0] + shaft.size[0])

    def test_carrier_ranked_greaves_have_no_coplanar_side_faces(self):
        carrier = next(m for m in build_all_models() if m.registry_id == "goliath_carrier")
        for leg_name, side in (("leg_fl", "r"), ("leg_fr", "l")):
            leg = next(part for part in carrier.parts if part.name == leg_name)
            base = next(cube for cube in leg.cubes if cube.name == "greave_" + leg_name[-2:])
            overlay = next(part for part in leg.children if part.name == "mutated_leg_plate_" + side)
            self.assertEqual(overlay.rank_min, "MUTATED")
            plate = overlay.cubes[0]
            limb = next(cube for cube in leg.cubes if cube.name == leg_name)
            self.assertGreater(plate.origin[0], limb.origin[0])
            self.assertLess(plate.origin[0] + plate.size[0], limb.origin[0] + limb.size[0])
            self.assertGreater(plate.origin[0], base.origin[0])
            self.assertLess(plate.origin[0] + plate.size[0], base.origin[0] + base.size[0])
            self.assertLess(plate.origin[2], base.origin[2] + base.size[2])
            self.assertGreater(plate.origin[2] + plate.size[2], base.origin[2] + base.size[2])
            self.assertLess(plate.origin[1], base.origin[1] + base.size[1])
            self.assertGreater(plate.origin[1] + plate.size[1], base.origin[1])

    def test_burrower_elite_dorsal_plates_attach_to_elite_shell(self):
        burrower = next(m for m in build_all_models() if m.registry_id == "burrower")
        body = next(p for p in burrower.parts if p.name == "body")
        shell = next(p for p in body.children if p.name == "elite_shell")
        plates = next(p for p in body.children if p.name == "elite_aura")
        self.assertEqual(shell.rank_min, "ELITE")
        self.assertEqual(plates.rank_min, "ELITE")
        self.assertIsNone(plates.anim_role)
        shell_cube = next(c for c in shell.cubes if c.name == "elite_carapace")
        cubes = {c.name: c for c in plates.cubes}
        def touches(a, ap, b, bp):
            return all(ap[i] + a.origin[i] <= bp[i] + b.origin[i] + b.size[i]
                       and bp[i] + b.origin[i] <= ap[i] + a.origin[i] + a.size[i]
                       for i in range(3))
        gem = cubes["burrower_aura_gem"]
        for name in ("burrower_aura_n", "burrower_aura_s"):
            plate = cubes[name]
            self.assertTrue(touches(plate, plates.pivot, shell_cube, shell.pivot))
            self.assertTrue(touches(plate, plates.pivot, gem, plates.pivot))

    def test_stalker_preserves_rest_pose_and_springs_do_not_advance_without_time(self):
        models = build_all_models()
        stalker = next(m for m in models if m.registry_id == "mycelial_stalker")
        pack_model_uvs(stalker)
        java = emit_java_model(stalker)
        self.assertIn("this.rightLeg.xRot = -0.22F +", java)
        self.assertIn("this.leftLeg.xRot = -0.22F +", java)
        for model in models:
            pack_model_uvs(model)
            java = emit_java_model(model)
            if "springState" in java:
                self.assertIn("* 0.05F, 0.0F, 0.10F", java)
                self.assertIn("if (dt > 0.0F) sp[2] = entity.getYRot();", java)

    def test_drill_phase_and_stalker_shins_use_continuous_movement(self):
        models = {m.registry_id: m for m in build_all_models()}
        burrower = models["burrower"]
        pack_model_uvs(burrower)
        java = emit_java_model(burrower)
        self.assertIn("this.drillHead.zRot = 0.0F + Mth.sin(ageInTicks * 0.45F + limbSwing * 0.35F + 0.0F) * 0.7853982F * 1.0F;", java)
        stalker = models["mycelial_stalker"]
        pack_model_uvs(stalker)
        java = emit_java_model(stalker)
        shin_lines = [line for line in java.splitlines() if "this.rShin.xRot =" in line or "this.lShin.xRot =" in line]
        self.assertEqual(2, len(shin_lines))
        for line in shin_lines:
            self.assertIn("limbSwingAmount", line)
            self.assertNotIn("attackSwing", line)
            self.assertNotIn("ageInTicks", line)

    def test_melee_arm_clearance_from_body(self):
        models = {m.registry_id: m for m in build_all_models()}
        brute_torso = next(p for p in models["chitin_brute"].parts if p.name == "torso")
        children = {p.name: p for p in brute_torso.children}
        # These limbs rotate around X, so their X extent is invariant throughout
        # the attack. Even the wider knuckle guards must clear the hip tassets.
        for side, sign in (("r", -1), ("l", 1)):
            arm = children["arm_" + side]
            forearm = arm.children[0]
            for cube in forearm.cubes:
                inner = arm.pivot[0] + forearm.pivot[0] + cube.origin[0]
                if sign < 0:
                    inner += cube.size[0]
                    self.assertLess(inner, -6.5)
                else:
                    self.assertGreater(inner, 6.5)

        warden = next(p for p in models["colony_warden"].parts if p.name == "torso")
        torso_cubes = {cube.name: cube for cube in warden.cubes}
        belt = torso_cubes["warden_belt"]
        for side in ("r", "l"):
            tasset = torso_cubes["tasset_" + side]
            self.assertNotEqual(belt.origin[2], tasset.origin[2])
            self.assertNotEqual(belt.origin[2] + belt.size[2], tasset.origin[2] + tasset.size[2])
        arms = {p.name: p for p in warden.children}
        right, left = arms["arm_r"], arms["arm_l"]
        self.assertLess(right.pivot[0] + right.cubes[0].origin[0] + right.cubes[0].size[0], -5.0)
        self.assertGreater(left.pivot[0] + left.cubes[0].origin[0], 5.0)
        arm_cubes = {cube.name: cube for cube in right.cubes}
        arm = arm_cubes["arm_r"]
        shaft = arm_cubes["halberd_shaft"]
        # Their former shared Y face produced interference when the arm swung.
        self.assertGreater(shaft.origin[1], arm.origin[1] + arm.size[1])

        stalker = next(p for p in models["mycelial_stalker"].parts if p.name == "torso")
        for side in ("r", "l"):
            arm = next(p for p in stalker.children if p.name == "arm_" + side)
            cubes = {cube.name: cube for cube in arm.cubes}
            limb, blade = cubes["arm_" + side], cubes["scythe_" + side]
            self.assertGreater(blade.origin[1], limb.origin[1] + limb.size[1])

        architect = next(p for p in models["spore_architect"].parts if p.name == "torso")
        arm = next(p for p in architect.children if p.name == "arm_r")
        cubes = {cube.name: cube for cube in arm.cubes}
        self.assertGreater(cubes["injector_claw"].origin[1],
                           cubes["arm_r"].origin[1] + cubes["arm_r"].size[1])
        for side, sign in (("r", -1), ("l", 1)):
            arm = next(p for p in architect.children if p.name == "arm_" + side)
            limb = next(c for c in arm.cubes if c.name == "arm_" + side)
            inner = arm.pivot[0] + limb.origin[0] + (limb.size[0] if sign < 0 else 0)
            self.assertLess(inner, -4.0) if sign < 0 else self.assertGreater(inner, 4.0)

    def test_combat_arm_pose_keeps_mantis_arms_outward(self):
        models = {m.registry_id: m for m in build_all_models()}
        stalker = models["mycelial_stalker"]
        pack_model_uvs(stalker)
        java = emit_java_model(stalker)
        self.assertIn("this.armR.zRot = 0.0F + aggro * 0.18F + 0.06F;", java)
        self.assertIn("this.armL.zRot = 0.0F - aggro * 0.18F - 0.06F;", java)
        warden = models["colony_warden"]
        pack_model_uvs(warden)
        self.assertIn("this.armL.yRot = 0.0F;", emit_java_model(warden))

    def test_combat_jaw_oscillation_does_not_jump_on_aggro_change(self):
        # Switching aggression must not change the phase or amplitude of an
        # age-based oscillation; the independently interpolated attack remains.
        for model in build_all_models():
            pack_model_uvs(model)
            java = emit_java_model(model)
            for line in java.splitlines():
                if ("jaw" in line.lower() or "mandible" in line.lower()) and "attackSwing *" in line:
                    self.assertNotIn("aggro", line, model.class_name)

    def test_all_17_models_pack_and_emit_cleanly(self):
        models = build_all_models()
        self.assertEqual(len(models), 20)
        for m in models:
            cubes = pack_model_uvs(m)
            self.assertGreater(len(cubes), 4, f"{m.class_name} should have rich multi-cube silhouette")
            java = emit_java_model(m)
            self.assertIn(f"public class {m.class_name}<T extends Entity> extends EntityModel<T>", java)
            self.assertIn(f'LayerDefinition.create(mesh, {m.tex_size[0]}, {m.tex_size[1]})', java)
            self.assertIn("public void setupAnim(", java)
            self.assertIn(".mirror(true)", java)
            if m.registry_id in ("hive_core", "apex_matriarch", "spore_behemoth"):
                self.assertEqual(m.tex_size, (512, 512))
                self.assertTrue(any(c.get("detail_tags") for c in cubes), f"{m.class_name} should define detail_tags")
            if m.registry_id in ("goliath_carrier", "colony_warden"):
                self.assertEqual(m.tex_size, (256, 256))
                self.assertTrue(any(c.get("detail_tags") for c in cubes), f"{m.class_name} should define detail_tags")
            if m.registry_id not in ("purifier_drone", "hive_core", "apex_matriarch", "colony_symbiont", "spore_glider"):
                self.assertIn("getEvolutionRank()", java)
                self.assertIn(".visible =", java)
            if m.registry_id == "colony_symbiont":
                self.assertIn("getCaste()", java)
                self.assertIn(".visible =", java)
            if m.registry_id == "hive_core":
                self.assertIn("hiveBoss.getBossPhase()", java)
            if m.registry_id == "apex_matriarch":
                self.assertIn("getMatriarchPhase()", java)

    def test_no_duplicate_part_names_and_manifest_sync(self):
        import json
        from scripts.model_studio.build_models import UV_SHARED_MODEL_ALIASES
        models = build_all_models()
        manifest_path = os.path.join(REPO_ROOT, "scripts", "model_studio", "exports", "uv_manifest.json")
        with open(manifest_path, encoding="utf-8") as f:
            manifest = json.load(f)
        expected_keys = {m.registry_id for m in models} | set(UV_SHARED_MODEL_ALIASES.keys())
        self.assertEqual(set(manifest.keys()), expected_keys)

        def walk_parts(parts, seen_names, class_name):
            for p in parts:
                self.assertNotIn(p.name, seen_names, f"Duplicate PartNode '{p.name}' in {class_name}")
                seen_names.add(p.name)
                for c in p.cubes:
                    self.assertTrue(all(isinstance(d, int) and d >= 1 for d in c.size),
                                    f"Invalid CubeSpec size {c.size} in {class_name}.{c.name}")
                walk_parts(p.children, seen_names, class_name)

        for m in models:
            walk_parts(m.parts, set(), m.class_name)
            self.assertEqual(tuple(manifest[m.registry_id]["tex_size"]), m.tex_size)

    def test_spring_damper_exact_fabrik_and_bbmodel_exports(self):
        from scripts.model_studio.bbmodel_exporter import export_bbmodel_dict, export_bedrock_geo_dict

        models = build_all_models()
        for m in models:
            pack_model_uvs(m)
            java = emit_java_model(m)
            if "springState" in java:
                self.assertIn("stepSpringDamperExact(", java)
                self.assertIn("damperExact(", java)
            if "arachnid_tibia" in java or "solveTwoBoneIK" in java:
                self.assertIn("solveFabrikChainAngles(", java)
                self.assertIn("stepLift_", java)

            bb = export_bbmodel_dict(m)
            self.assertEqual(bb["meta"]["model_format"], "modded_entity")
            self.assertEqual(bb["resolution"]["width"], m.tex_size[0])
            self.assertGreater(len(bb["elements"]), 0)
            self.assertGreater(len(bb["outliner"]), 0)
            self.assertGreater(len(bb["textures"]), 0)
            self.assertGreater(len(bb["animations"]), 0)

            geo = export_bedrock_geo_dict(m)
            self.assertEqual(geo["format_version"], "1.12.0")
            self.assertGreater(len(geo["minecraft:geometry"][0]["bones"]), 0)

    def test_block_surface_textures_are_applied_to_exposed_faces(self):
        from scripts.model_studio.block_item_3d import build_3d_block_models

        models = build_3d_block_models()
        expected = {
            "chitin_pillar": [(0, "down", "chitin_pillar_top"), (2, "up", "chitin_pillar_top")],
            "matriarch_altar": [(14, "up", "matriarch_altar_top")],
            "purification_pylon": [(9, "up", "purification_pylon_top")],
            "spore_vent": [(0, "down", "spore_vent_bottom"), (6, "up", "spore_vent_top")],
        }
        for name, faces in expected.items():
            for index, side, texture in faces:
                with self.subTest(model=name, side=side, texture=texture):
                    self.assertEqual(models[name]["textures"][texture], "mycelialmind:block/" + texture)
                    self.assertEqual(models[name]["elements"][index]["faces"][side]["texture"], "#" + texture)
                    self.assertEqual(models[name]["elements"][index]["faces"][side]["uv"], [0.0, 0.0, 16.0, 16.0])

    def test_3d_block_and_item_models_valid(self):
        from scripts.model_studio.block_item_3d import build_3d_block_models, build_3d_item_models

        blocks = build_3d_block_models()
        items = build_3d_item_models()
        self.assertEqual(len(blocks), 24)  # Includes chitin_pillar_horizontal and reclaimed_bloom.
        self.assertEqual(len(items), 35)   # 11 masterwork + 4 chitin armor + 17 tactical/biotech/relics + 3 sculpted materials
        atlas_root = os.path.join(REPO_ROOT, "src", "main", "resources", "assets", "mycelialmind", "textures")
        for name, m in list(blocks.items()) + list(items.items()):
            if "elements" not in m:
                self.assertIn("parent", m, f"{name} missing both elements and parent")
                continue
            self.assertGreaterEqual(len(m["elements"]), 4, f"{name} should be multi-element 3D")
            if name in items:
                self.assertGreaterEqual(len(m["elements"]), 6, f"{name} should have rich sculpted 3D item geometry")
            self.assertIn("textures", m, f"{name} missing textures")
            for key, tex_ref in m["textures"].items():
                if tex_ref.startswith("mycelialmind:"):
                    rel = tex_ref.split(":", 1)[1] + ".png"
                    self.assertTrue(os.path.exists(os.path.join(atlas_root, rel)), f"{name} missing texture {tex_ref}")
            for el in m["elements"]:
                for c in el["from"] + el["to"]:
                    self.assertTrue(-16.0 <= c <= 32.0, f"{name} coord out of range: {c}")
                dx = abs(el["to"][0] - el["from"][0])
                dy = abs(el["to"][1] - el["from"][1])
                dz = abs(el["to"][2] - el["from"][2])
                dims_by_face = {
                    "north": (dx, dy),
                    "south": (dx, dy),
                    "east": (dz, dy),
                    "west": (dz, dy),
                    "up": (dx, dz),
                    "down": (dx, dz),
                }
                for face_name, face_data in el["faces"].items():
                    u0, v0, u1, v1 = face_data["uv"]
                    for u in (u0, v0, u1, v1):
                        self.assertTrue(0.0 <= u <= 16.0, f"{name} UV out of range: {u}")
                    if face_data["texture"] == "#atlas":
                        col = int(u0 // 4.0)
                        row = int(v0 // 4.0)
                        self.assertGreaterEqual(u0, col * 4.0 + 0.149, f"{name}.{face_name} UV bleeds left of tile")
                        self.assertLessEqual(u1, col * 4.0 + 3.851, f"{name}.{face_name} UV bleeds right of tile")
                        self.assertGreaterEqual(v0, row * 4.0 + 0.149, f"{name}.{face_name} UV bleeds top of tile")
                        self.assertLessEqual(v1, row * 4.0 + 3.851, f"{name}.{face_name} UV bleeds bottom of tile")
                        fw, fh = dims_by_face[face_name]
                        if 1.0 <= fw <= 14.8 and 1.0 <= fh <= 14.8:
                            uv_aspect = (u1 - u0) / (v1 - v0)
                            face_aspect = fw / fh
                            self.assertAlmostEqual(
                                uv_aspect,
                                face_aspect,
                                delta=face_aspect * 0.05,
                                msg=f"{name}.{face_name} distorted UV aspect {uv_aspect:.3f} vs face {face_aspect:.3f}",
                            )
        for name, m in items.items():
            self.assertIn("display", m, f"3D item {name} missing display transforms")

    def test_mycelial_tendrils_have_branching_fronds(self):
        from scripts.model_studio.block_item_3d import build_3d_block_models

        model = build_3d_block_models()["mycelial_tendrils"]
        elements = model["elements"]
        self.assertGreaterEqual(len(elements), 20)
        for element in elements:
            self.assertTrue(all(0 <= value <= 16 for value in element["from"] + element["to"]))
        self.assertGreaterEqual(sum(e.get("shade") is False for e in elements), 4)

    def test_reclaimed_blooms_are_distinct_and_fit_the_block(self):
        from scripts.model_studio.block_item_3d import build_3d_block_models

        models = build_3d_block_models()
        names = ["reclaimed_bloom", *("reclaimed_bloom_" + name for name in
                 ("melee", "projectile", "fire", "explosion", "magic"))]
        fingerprints = set()
        for name in names:
            elements = models[name]["elements"]
            if name == "reclaimed_bloom":
                self.assertGreaterEqual(len(elements), 40)
            else:
                self.assertTrue(22 <= len(elements) <= 30, name)
            for element in elements:
                self.assertTrue(all(0 <= value <= 16 for value in element["from"] + element["to"]), name)
            fingerprints.add(tuple(sorted((tuple(e["from"]), tuple(e["to"])) for e in elements)))
        self.assertEqual(len(fingerprints), 6)

    def test_seven_hand_relics_use_individual_atlases(self):
        from scripts.model_studio.block_item_3d import build_3d_item_models
        from scripts.texture_studio.generators.atlas_3d import ATLAS_SPECS

        relic_atlases = {
            "synaptic_suppressor": "atlas_relic_synaptic_suppressor",
            "tide_beacon": "atlas_relic_tide_beacon",
            "overmind_crown": "atlas_relic_overmind_crown",
            "quorum_seal": "atlas_relic_quorum_seal",
            "rift_catalyst": "atlas_relic_rift_catalyst",
            "hive_heart": "atlas_relic_hive_heart",
            "overmind_essence": "atlas_relic_overmind_essence",
        }
        items = build_3d_item_models()
        self.assertEqual(len(set(relic_atlases.values())), len(relic_atlases))
        for item_id, atlas_name in relic_atlases.items():
            with self.subTest(item=item_id):
                self.assertIn(atlas_name, ATLAS_SPECS)
                self.assertEqual(items[item_id]["textures"]["atlas"], f"mycelialmind:model_atlas/{atlas_name}")
                self.assertGreaterEqual(len(items[item_id]["elements"]), 8)
                self.assertIn("firstperson_righthand", items[item_id]["display"])
                self.assertIn("thirdperson_righthand", items[item_id]["display"])

    def test_3d_items_no_interpenetration_and_connected(self):
        import math
        from collections import deque
        from scripts.model_studio.block_item_3d import build_3d_block_models, build_3d_item_models

        def element_obb(el):
            fx, fy, fz = el["from"]
            tx, ty, tz = el["to"]
            cx, cy, cz = (fx + tx) * 0.5, (fy + ty) * 0.5, (fz + tz) * 0.5
            hx, hy, hz = (tx - fx) * 0.5, (ty - fy) * 0.5, (tz - fz) * 0.5
            axes = [(1.0, 0.0, 0.0), (0.0, 1.0, 0.0), (0.0, 0.0, 1.0)]
            rot = el.get("rotation")
            if rot:
                ox, oy, oz = rot["origin"]
                ang = math.radians(rot["angle"])
                c, s = math.cos(ang), math.sin(ang)
                ax = rot["axis"]

                def rot_vec(vx, vy, vz):
                    if ax == "x":
                        return (vx, vy * c - vz * s, vy * s + vz * c)
                    if ax == "y":
                        return (vx * c + vz * s, vy, -vx * s + vz * c)
                    return (vx * c - vy * s, vx * s + vy * c, vz)

                dx, dy, dz = rot_vec(cx - ox, cy - oy, cz - oz)
                cx, cy, cz = ox + dx, oy + dy, oz + dz
                axes = [rot_vec(*a) for a in axes]
            return (cx, cy, cz), (hx, hy, hz), axes

        def obb_overlap(obb_a, obb_b, margin):
            ca, ha, aa = obb_a
            cb, hb, ab = obb_b
            ha = (max(0.0, ha[0] + margin), max(0.0, ha[1] + margin), max(0.0, ha[2] + margin))
            hb = (max(0.0, hb[0] + margin), max(0.0, hb[1] + margin), max(0.0, hb[2] + margin))
            t = (cb[0] - ca[0], cb[1] - ca[1], cb[2] - ca[2])

            def dot(u, v):
                return u[0] * v[0] + u[1] * v[1] + u[2] * v[2]

            def cross(u, v):
                return (u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0])

            test_axes = list(aa) + list(ab)
            for u in aa:
                for v in ab:
                    cr = cross(u, v)
                    if dot(cr, cr) > 1e-8:
                        test_axes.append(cr)

            for axis in test_axes:
                norm = math.sqrt(dot(axis, axis))
                if norm < 1e-8:
                    continue
                ax = (axis[0] / norm, axis[1] / norm, axis[2] / norm)
                ra = sum(ha[i] * abs(dot(aa[i], ax)) for i in range(3))
                rb = sum(hb[i] * abs(dot(ab[i], ax)) for i in range(3))
                if abs(dot(t, ax)) >= ra + rb:
                    return False
            return True

        items = build_3d_item_models()
        blocks = build_3d_block_models()
        fingerprints = {}
        for name, m in list(items.items()) + list(blocks.items()):
            if "elements" not in m:
                continue
            fp = tuple(sorted(
                (tuple(el["from"]), tuple(el["to"]), el.get("rotation", {}).get("angle", 0.0))
                for el in m["elements"]
            ))
            self.assertNotIn(
                fp,
                fingerprints,
                f"3D model '{name}' shares identical geometry with '{fingerprints.get(fp)}' (must be 100% unique!)",
            )
            fingerprints[fp] = name
            obbs = [element_obb(el) for el in m["elements"]]
            n = len(obbs)
            adj = {i: set() for i in range(n)}
            for i in range(n):
                for j in range(i + 1, n):
                    self.assertFalse(
                        obb_overlap(obbs[i], obbs[j], -0.02),
                        f"3D model '{name}' elements {i} and {j} interpenetrate!",
                    )
                    # Rotated ornaments must meet their supporting geometry.
                    strict_contact = {"synaptic_graft", "chitin_helmet", "chitin_chestplate"}
                    contact_margin = 0.00001 if name in strict_contact else 0.15
                    if obb_overlap(obbs[i], obbs[j], contact_margin):
                        adj[i].add(j)
                        adj[j].add(i)
            seen = {0}
            q = deque([0])
            while q:
                cur = q.popleft()
                for nxt in adj[cur]:
                    if nxt not in seen:
                        seen.add(nxt)
                        q.append(nxt)
            self.assertEqual(len(seen), n, f"3D model '{name}' has disconnected floating parts! Connected {sorted(seen)} of {n}")

    def test_bioluminescent_cap_stalk_reaches_gills(self):
        import math
        from scripts.model_studio.block_item_3d import build_3d_block_models

        elements = build_3d_block_models()["bioluminescent_mycelial_cap"]["elements"]
        stalk, gills = elements[1], elements[2]
        rotation = stalk["rotation"]
        self.assertEqual(rotation["axis"], "x")
        angle = math.radians(rotation["angle"])
        _, oy, oz = rotation["origin"]
        # Check actual rotated corners, not the generous connectivity tolerance.
        corners = [(oy + (y - oy) * math.cos(angle) - (z - oz) * math.sin(angle),
                    oz + (y - oy) * math.sin(angle) + (z - oz) * math.cos(angle))
                   for y in (stalk["from"][1], stalk["to"][1])
                   for z in (stalk["from"][2], stalk["to"][2])]
        top_y, top_z = max(corners)
        self.assertGreater(top_y, gills["from"][1])
        self.assertLess(top_y - gills["from"][1], 0.04)
        self.assertTrue(gills["from"][2] < top_z < gills["to"][2])

    def test_mob_skeleton_continuity_and_proportions(self):
        from scripts.model_studio.block_item_3d import build_3d_block_models, build_3d_item_models

        ORBITAL_ROLES = {"orbit_ring_a", "orbit_ring_b", "orbit_orb"}
        ORBITAL_NAMES = {
            "rib_n", "rib_s", "rib_e", "rib_w", "rib_ne", "rib_nw", "rib_se", "rib_sw",
            "elite_crown", "elite_echo_halo", "elite_halo", "elite_satellite",
            "mutated_ring", "phase2_aegis_halo", "phase2_aura", "phase3_spire",
        }

        def cubes_world_aabb(cubes, ox, oy, oz):
            xs, ys, zs = [], [], []
            for c in cubes:
                cx, cy, cz = c.origin
                sx, sy, sz = c.size
                xs.extend([ox + cx, ox + cx + sx])
                ys.extend([oy + cy, oy + cy + sy])
                zs.extend([oz + cz, oz + cz + sz])
            return (min(xs), min(ys), min(zs), max(xs), max(ys), max(zs))

        def aabb_gap(a, b):
            dx = max(0.0, max(a[0] - b[3], b[0] - a[3]))
            dy = max(0.0, max(a[1] - b[4], b[1] - a[4]))
            dz = max(0.0, max(a[2] - b[5], b[2] - a[5]))
            return (dx * dx + dy * dy + dz * dz) ** 0.5

        for m in build_all_models():
            def check_tree(nodes, parent_aabb, px, py, pz):
                for p in nodes:
                    wx, wy, wz = px + p.pivot[0], py + p.pivot[1], pz + p.pivot[2]
                    my_aabb = cubes_world_aabb(p.cubes, wx, wy, wz) if p.cubes else (wx, wy, wz, wx, wy, wz)
                    is_orbital = (p.anim_role in ORBITAL_ROLES) or (p.name in ORBITAL_NAMES)
                    if parent_aabb is not None and not is_orbital:
                        gap = aabb_gap(my_aabb, parent_aabb)
                        self.assertLessEqual(
                            gap,
                            1.5,
                            f"{m.class_name}.{p.name} detached from parent (gap={gap:.2f})",
                        )
                    check_tree(p.children, my_aabb, wx, wy, wz)

            check_tree(m.parts, None, 0.0, 0.0, 0.0)

        items = build_3d_item_models()
        for weapon in ("symbiotic_blade", "enzyme_lance"):
            ys = [c for el in items[weapon]["elements"] for c in (el["from"][1], el["to"][1])]
            self.assertGreaterEqual(max(ys) - min(ys), 15.5, f"{weapon} should span full weapon length")

        # Slimness proportion assertions for 70/20/10 weapon ergonomics
        blade_els = items["symbiotic_blade"]["elements"]
        blade_grip = min(
            (el for el in blade_els if el["from"][1] < 3.0 and el["to"][1] <= 5.0),
            key=lambda e: e["to"][0] - e["from"][0],
        )
        self.assertLessEqual(blade_grip["to"][0] - blade_grip["from"][0], 1.5)
        blade_fuller = min(
            (el for el in blade_els if el["from"][1] >= 5.0 and el["to"][1] >= 12.0),
            key=lambda e: e["to"][0] - e["from"][0],
        )
        self.assertLessEqual(blade_fuller["to"][0] - blade_fuller["from"][0], 1.2)

        lance_els = items["enzyme_lance"]["elements"]
        lance_shaft = min(
            (el for el in lance_els if (el["to"][1] - el["from"][1]) >= 2.5 and el["to"][1] <= 8.6),
            key=lambda e: e["to"][0] - e["from"][0],
        )
        self.assertLessEqual(lance_shaft["to"][0] - lance_shaft["from"][0], 1.2)

    def test_all_3d_block_and_item_jsons_have_no_coplanar_z_fighting(self):
        import json
        from pathlib import Path

        def overlap_1d(a1, a2, b1, b2, eps=1e-4):
            return min(a2, b2) - max(a1, b1) > eps

        models_root = Path("src/main/resources/assets/mycelialmind/models")
        hits = []
        for kind in ("block", "item"):
            for path in sorted((models_root / kind).glob("*.json")):
                data = json.loads(path.read_text(encoding="utf-8"))
                aa = [(i, el) for i, el in enumerate(data.get("elements", [])) if "rotation" not in el]
                for idx in range(len(aa)):
                    i, e1 = aa[idx]
                    f1, t1 = e1["from"], e1["to"]
                    faces1 = e1.get("faces", {})
                    for jdx in range(idx + 1, len(aa)):
                        j, e2 = aa[jdx]
                        f2, t2 = e2["from"], e2["to"]
                        faces2 = e2.get("faces", {})
                        for fn, c1, c2, u, v in (
                            ("west", f1[0], f2[0], 1, 2),
                            ("east", t1[0], t2[0], 1, 2),
                            ("down", f1[1], f2[1], 0, 2),
                            ("up", t1[1], t2[1], 0, 2),
                            ("north", f1[2], f2[2], 0, 1),
                            ("south", t1[2], t2[2], 0, 1),
                        ):
                            if (
                                fn in faces1
                                and fn in faces2
                                and abs(c1 - c2) < 1e-4
                                and overlap_1d(f1[u], t1[u], f2[u], t2[u])
                                and overlap_1d(f1[v], t1[v], f2[v], t2[v])
                            ):
                                hits.append(f"{kind}/{path.name} elem {i}&{j} {fn}@{c1}")
        self.assertEqual(hits, [], f"Coplanar Z-fighting faces found: {hits}")

    def test_boss_phase_organs_emit_reactive_state_machine_animations(self):
        from scripts.model_studio.java_emitter import ANIM_ROLES

        for role in ("boss_organ_vent", "boss_organ_spire", "boss_organ_wing_r", "boss_organ_wing_l"):
            self.assertIn(role, ANIM_ROLES)

        models = {m.registry_id: m for m in build_all_models()}
        for boss_id, required_token in (
            ("spore_behemoth", "vSwell_phase2DorsalVentCrown"),
            ("hive_core", "this.phase3OvermindCrown.y"),
            ("apex_matriarch", "this.p3ImperialAureole.y"),
        ):
            model = models[boss_id]
            pack_model_uvs(model)
            java = emit_java_model(model)
            self.assertIn("organBoss.getCombatState()", java, boss_id)
            self.assertIn("organBoss.getStateProgress()", java, boss_id)
            self.assertIn("organBoss.isCarapaceBroken() || organBoss.isBossStaggered()", java, boss_id)
            self.assertIn(required_token, java, boss_id)

    def test_five_combat_mobs_use_redesigned_species_elite_organs(self):
        def walk_cubes(parts):
            for p in parts:
                for c in p.cubes:
                    yield c.name
                yield from walk_cubes(p.children)

        models = {m.registry_id: m for m in build_all_models()}
        expected = {
            "chitin_brute": (
                ("brute_ram_brow", "brute_ram_horn_c", "brute_ram_core"),
                ("brute_crown_1", "brute_crown_2", "brute_crown_3"),
            ),
            "mycelial_stalker": (
                ("stalker_crest_keel", "stalker_sail_root", "stalker_sail_gland"),
                ("hood_crown_1", "stalker_aura_n"),
            ),
            "colony_warden": (
                ("warden_crest_ridge", "warden_crest_plume", "aegis_yoke", "aegis_core"),
                ("warden_crown_1", "halo_top"),
            ),
            "goliath_carrier": (
                ("carrier_chimney_stack", "carrier_chimney_plume", "howdah_bulwark_f", "howdah_regulator_gem"),
                ("carrier_crown_1", "carrier_halo_n"),
            ),
            "synapse_weaver": (
                ("weaver_fork_bridge", "weaver_fork_prong_r", "weaver_cap_cell_r", "weaver_cap_tip_l"),
                ("halo_t2_n", "elite_orb_1"),
            ),
        }
        for mob_id, (required, removed) in expected.items():
            names = set(walk_cubes(models[mob_id].parts))
            for cube in required:
                self.assertIn(cube, names, f"{mob_id} missing {cube}")
            for cube in removed:
                self.assertNotIn(cube, names, f"{mob_id} still has legacy {cube}")

    def test_elite_organs_emit_reactive_mycelial_mob_state_reads(self):
        from scripts.model_studio.java_emitter import ANIM_ROLES

        self.assertIn("elite_organ_crest", ANIM_ROLES)
        self.assertIn("elite_organ_resonance", ANIM_ROLES)

        models = {m.registry_id: m for m in build_all_models()}
        for mob_id in ("chitin_brute", "synapse_weaver", "mycelial_stalker", "goliath_carrier", "colony_warden"):
            model = models[mob_id]
            pack_model_uvs(model)
            java = emit_java_model(model)
            self.assertIn("organMob.isDesynced()", java, mob_id)
            self.assertIn("organMob.getAdaptationExposureTicks()", java, mob_id)
            self.assertIn("organMob.isFrenzyActive()", java, mob_id)


if __name__ == "__main__":
    unittest.main()
