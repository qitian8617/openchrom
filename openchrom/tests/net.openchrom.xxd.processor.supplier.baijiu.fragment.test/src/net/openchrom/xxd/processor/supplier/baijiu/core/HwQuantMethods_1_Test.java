/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.xxd.processor.supplier.baijiu.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Hand calculation for normalization, corrected normalization, working
 * curves, the shared archive, and joint calculation. Single-point factors
 * stay on {@link ExternalStandardMath} and {@link InternalStandardMath}.
 */
public class HwQuantMethods_1_Test {

	@BeforeEach
	public void clearArchive() {

		QuantResultArchive.clear();
	}

	@Test
	public void normalizationIsResponseOverSumTimesScale() {

		NormalizationMath.Outcome outcome = NormalizationMath.normalization(new double[]{10.0d, 30.0d, 60.0d}, 0.9d, 1.0d);
		assertTrue(outcome.ok);
		assertEquals(9.0d, outcome.percent[0], 1.0e-12d);
		assertEquals(27.0d, outcome.percent[1], 1.0e-12d);
		assertEquals(54.0d, outcome.percent[2], 1.0e-12d);
	}

	@Test
	public void correctedNormalizationRefusesAMissingFactor() {

		NormalizationMath.Outcome refused = NormalizationMath.correctedNormalization(new double[]{10.0d, 20.0d}, new double[]{2.0d, Double.NaN}, 1.0d, 1.0d);
		assertFalse(refused.ok);
		NormalizationMath.Outcome outcome = NormalizationMath.correctedNormalization(new double[]{10.0d, 20.0d}, new double[]{2.0d, 1.0d}, 1.0d, 1.0d);
		assertTrue(outcome.ok);
		assertEquals(50.0d, outcome.percent[0], 1.0e-12d);
		assertEquals(50.0d, outcome.percent[1], 1.0e-12d);
	}

	@Test
	public void throughOriginLineMatchesSinglePointExternalStandard() {

		WorkingCurve curve = WorkingCurve.fit(new double[]{1.0d, 2.0d}, new double[]{10.0d, 20.0d}, 1, true);
		assertTrue(curve.isValid());
		assertEquals(0.0d, curve.getA(), 1.0e-12d);
		assertEquals(10.0d, curve.getB(), 1.0e-12d);
		assertEquals(3.0d, curve.concentrationOf(30.0d), 1.0e-12d);
		WorkingCurve one = WorkingCurve.fit(new double[]{2.0d}, new double[]{8.0d}, 2, false);
		assertTrue(one.isThroughOrigin());
		assertEquals(1, one.getOrder());
		assertEquals(4.0d, one.getB(), 1.0e-12d);
		assertEquals(2.0d, one.concentrationOf(8.0d), 1.0e-12d);
		assertEquals(ExternalStandardMath.concentrationGramsPerLiter(ExternalStandardMath.responseFactor(2.0d, 8.0d), 8.0d), one.concentrationOf(8.0d), 1.0e-12d);
	}

	@Test
	public void interceptLineClampsANegativeConcentration() {

		WorkingCurve curve = WorkingCurve.fit(new double[]{1.0d, 2.0d, 3.0d}, new double[]{5.0d, 7.0d, 9.0d}, 1, false);
		assertTrue(curve.isValid());
		assertEquals(3.0d, curve.getA(), 1.0e-9d);
		assertEquals(2.0d, curve.getB(), 1.0e-9d);
		assertEquals(4.0d, curve.concentrationOf(11.0d), 1.0e-9d);
		assertEquals(0.0d, curve.concentrationOf(1.0d), 0.0d);
	}

	@Test
	public void parabolaAndThroughOriginBlankUseTheManualAxes() {

		WorkingCurve parabola = WorkingCurve.fit(new double[]{1.0d, 2.0d, 3.0d}, new double[]{4.0d, 9.0d, 16.0d}, 2, false);
		assertTrue(parabola.isValid());
		assertEquals(1.0d, parabola.getA(), 1.0e-8d);
		assertEquals(2.0d, parabola.getB(), 1.0e-8d);
		assertEquals(1.0d, parabola.getC(), 1.0e-8d);
		assertEquals(2.0d, parabola.concentrationOf(9.0d), 1.0e-8d);
		WorkingCurve through = WorkingCurve.fit(new double[]{1.0d, 2.0d, 4.0d}, new double[]{2.5d, 6.0d, 16.0d}, 2, true);
		assertEquals(0.0d, through.getA(), 1.0e-8d);
		assertEquals(2.0d, through.getB(), 1.0e-6d);
		assertEquals(0.5d, through.getC(), 1.0e-6d);
		assertEquals(2.0d, through.concentrationOf(6.0d), 1.0e-6d);
		WorkingCurve blanked = WorkingCurve.fit(new double[]{0.0d, 1.0d, 2.0d}, new double[]{2.0d, 12.0d, 22.0d}, 1, true);
		assertEquals(2.0d, blanked.getBlankResponse(), 1.0e-12d);
		assertEquals(10.0d, blanked.getB(), 1.0e-9d);
		assertEquals(1.0d, blanked.concentrationOf(12.0d), 1.0e-9d);
	}

	@Test
	public void archiveAveragesAndRejectsADifferentComponentOrder() {

		assertEquals("", QuantResultArchive.store("std-1", List.of(row("a", 10.0d, 0.10d, 1.0d), row("b", 4.0d, 0.20d, 2.0d))));
		assertEquals("", QuantResultArchive.store("std-2", List.of(row("a", 30.0d, 0.30d, 3.0d), row("b", 8.0d, 0.40d, 6.0d))));
		assertFalse(QuantResultArchive.store("bad", List.of(row("b", 1.0d, 1.0d, 1.0d), row("a", 1.0d, 1.0d, 1.0d))).isEmpty());
		List<QuantResultArchive.Row> average = QuantResultArchive.average();
		assertEquals(20.0d, average.get(0).getArea(), 0.0d);
		assertEquals(0.20d, average.get(0).getResponseFactor(), 1.0e-12d);
		assertEquals(2.0d, average.get(0).getConcentration(), 0.0d);
		assertEquals(4.0d, average.get(1).getConcentration(), 0.0d);
		assertEquals("", QuantResultArchive.remove(0));
		assertEquals(1, QuantResultArchive.size());
	}

	@Test
	public void jointSinglePointAveragesFactorsThenQuantifiesTheSample() {

		JointCalculation.Injection first = standard("std-1", 1.0d, 10.0d);
		JointCalculation.Injection second = standard("std-2", 1.0d, 20.0d);
		JointCalculation.Injection sample = sample("sample", 100.0d);
		JointCalculation.Result result = JointCalculation.run(JointCalculation.Mode.SINGLE_POINT, List.of(first, second), List.of(sample), false, 1, true, 2.0d, 1.0d);
		assertTrue(result.ok, result.reason);
		assertEquals(0.075d, result.responseFactors.get("a"), 1.0e-12d);
		assertEquals(15.0d, result.samples.get(0).concentration[0], 1.0e-12d);
	}

	@Test
	public void jointInternalStandardKeepsTheSampleAmountSeparate() {

		JointCalculation.Reading standardReading = new JointCalculation.Reading("a", "A", 2.0d, 10.0d, 5.0d, 1.0d, true);
		JointCalculation.Reading sampleReading = new JointCalculation.Reading("a", "A", 0.0d, 20.0d, 5.0d, 0.5d, true);
		JointCalculation.Result result = JointCalculation.run(JointCalculation.Mode.SINGLE_POINT, List.of(new JointCalculation.Injection("std", List.of(standardReading))), List.of(new JointCalculation.Injection("sample", List.of(sampleReading))), true, 1, true, 1.0d, 1.0d);
		assertTrue(result.ok, result.reason);
		assertEquals(1.0d, result.responseFactors.get("a"), 1.0e-12d);
		assertEquals(2.0d, result.samples.get(0).concentration[0], 1.0e-12d);
	}

	@Test
	public void jointMultipointAndCorrectedNormalizationStopOnTheFailingChromatogram() {

		JointCalculation.Injection low = standard("low", 1.0d, 10.0d);
		JointCalculation.Injection high = standard("high", 2.0d, 20.0d);
		JointCalculation.Injection sample = sample("sample", 30.0d);
		JointCalculation.Result multipoint = JointCalculation.run(JointCalculation.Mode.MULTI_POINT, List.of(low, high), List.of(sample), false, 1, true, 1.0d, 1.0d);
		assertTrue(multipoint.ok, multipoint.reason);
		assertEquals(3.0d, multipoint.samples.get(0).concentration[0], 1.0e-9d);
		JointCalculation.Result corrected = JointCalculation.run(JointCalculation.Mode.CORRECTED_NORMALIZATION, List.of(low, high), List.of(sample("sample", 10.0d), extra("other")), false, 1, false, 1.0d, 1.0d);
		assertTrue(corrected.ok, corrected.reason);
		assertEquals(100.0d, corrected.samples.get(0).concentration[0], 1.0e-9d);
		JointCalculation.Injection broken = new JointCalculation.Injection("broken-std", List.of(new JointCalculation.Reading("a", "A", 1.0d, 0.0d, Double.NaN, Double.NaN, false)));
		JointCalculation.Result stopped = JointCalculation.run(JointCalculation.Mode.SINGLE_POINT, List.of(low, broken), List.of(sample), false, 1, true, 1.0d, 1.0d);
		assertFalse(stopped.ok);
		assertEquals("broken-std", stopped.failedLabel);
		assertTrue(stopped.samples.isEmpty());
	}

	private static QuantResultArchive.Row row(String id, double area, double rf, double concentration) {

		return new QuantResultArchive.Row(id, id, area, Double.NaN, rf, concentration);
	}

	private static JointCalculation.Injection standard(String label, double concentration, double response) {

		return new JointCalculation.Injection(label, List.of(new JointCalculation.Reading("a", "A", concentration, response, Double.NaN, Double.NaN, true)));
	}

	private static JointCalculation.Injection sample(String label, double response) {

		return new JointCalculation.Injection(label, List.of(new JointCalculation.Reading("a", "A", 0.0d, response, Double.NaN, Double.NaN, true)));
	}

	private static JointCalculation.Injection extra(String label) {

		return new JointCalculation.Injection(label, List.of(new JointCalculation.Reading("a", "A", 0.0d, 10.0d, Double.NaN, Double.NaN, true)));
	}
}
