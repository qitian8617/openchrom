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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One pass over marked standard and sample injections.
 * <ol>
 * <li>Each standard is quantified and returned as an archive sheet, in order.</li>
 * <li>Single-point and corrected normalization average those response factors
 * and write them back for the caller to store on the method.</li>
 * <li>Multipoint fits one working curve per component.</li>
 * <li>Each sample is then quantified. The first failure stops the pass and
 * names the chromatogram that failed.</li>
 * </ol>
 * Single-point factors reuse {@link ExternalStandardMath} and
 * {@link InternalStandardMath}. Sample amount may differ from the standard.
 */
public final class JointCalculation {

	public enum Mode {
		CORRECTED_NORMALIZATION, SINGLE_POINT, MULTI_POINT
	}

	public static final class Reading {

		public final String id;
		public final String name;
		public final double knownConcentration;
		public final double response;
		public final double istdResponse;
		public final double istdAmount;
		public final boolean matched;

		public Reading(String id, String name, double knownConcentration, double response, double istdResponse, double istdAmount, boolean matched) {

			this.id = id == null ? "" : id;
			this.name = name == null || name.isBlank() ? this.id : name;
			this.knownConcentration = knownConcentration;
			this.response = response;
			this.istdResponse = istdResponse;
			this.istdAmount = istdAmount;
			this.matched = matched;
		}
	}

	public static final class Injection {

		public final String label;
		public final List<Reading> readings;

		public Injection(String label, List<Reading> readings) {

			this.label = label == null ? "" : label;
			this.readings = readings == null ? List.of() : List.copyOf(readings);
		}
	}

	public static final class SampleResult {

		public final String label;
		public final List<String> ids;
		public final double[] concentration;

		public SampleResult(String label, List<String> ids, double[] concentration) {

			this.label = label == null ? "" : label;
			this.ids = ids == null ? List.of() : List.copyOf(ids);
			this.concentration = concentration == null ? new double[0] : concentration.clone();
		}
	}

	public static final class Result {

		public final boolean ok;
		public final String failedLabel;
		public final String reason;
		public final Map<String, Double> responseFactors;
		public final Map<String, WorkingCurve> curves;
		public final List<QuantResultArchive.Sheet> standards;
		public final List<SampleResult> samples;

		private Result(boolean ok, String failedLabel, String reason, Map<String, Double> responseFactors, Map<String, WorkingCurve> curves, List<QuantResultArchive.Sheet> standards, List<SampleResult> samples) {

			this.ok = ok;
			this.failedLabel = failedLabel == null ? "" : failedLabel;
			this.reason = reason == null ? "" : reason;
			this.responseFactors = responseFactors == null ? Map.of() : Map.copyOf(responseFactors);
			this.curves = curves == null ? Map.of() : Map.copyOf(curves);
			this.standards = standards == null ? List.of() : List.copyOf(standards);
			this.samples = samples == null ? List.of() : List.copyOf(samples);
		}
	}

	private JointCalculation() {

	}

	public static Result run(Mode mode, List<Injection> standards, List<Injection> samples, boolean internalStandard, int curveOrder, boolean throughOrigin, double multiplier, double divisor) {

		if(mode == null) {
			return fail("", "\u672a\u9009\u62e9\u5b9a\u91cf\u65b9\u6cd5\u3002", List.of());
		}
		if(!ConcentrationScale.usable(multiplier, divisor)) {
			return fail("", "\u4e58\u6570\u6216\u9664\u6570\u65e0\u6548\u3002", List.of());
		}
		List<Injection> standardList = standards == null ? List.of() : standards;
		List<Injection> sampleList = samples == null ? List.of() : samples;
		if(standardList.isEmpty()) {
			return fail("", "\u6ca1\u6709\u6807\u8bb0\u4e3a\u6807\u51c6\u7684\u8c31\u56fe\u3002", List.of());
		}
		List<String> ids = idsOf(standardList.get(0));
		if(ids.isEmpty()) {
			return fail(standardList.get(0).label, "\u6807\u51c6\u8c31\u56fe\u6ca1\u6709\u53ef\u5b9a\u91cf\u7684\u7ec4\u5206\u3002", List.of());
		}
		List<QuantResultArchive.Sheet> archived = new ArrayList<>();
		List<Map<String, Double>> factorRows = new ArrayList<>();
		for(Injection standard : standardList) {
			String mismatch = sameIds(standard, ids);
			if(mismatch != null) {
				return fail(standard.label, mismatch, archived);
			}
			String problem = injectionProblem(standard, internalStandard, true);
			if(problem != null) {
				return fail(standard.label, problem, archived);
			}
			Map<String, Double> factors = new LinkedHashMap<>();
			List<QuantResultArchive.Row> rows = new ArrayList<>();
			for(Reading reading : standard.readings) {
				double rf = factor(reading, internalStandard);
				if(!Double.isFinite(rf) || rf <= 0.0d) {
					return fail(standard.label, reading.name + " \u7684\u6821\u6b63\u56e0\u5b50\u65e0\u6548\u3002", archived);
				}
				factors.put(reading.id, rf);
				rows.add(new QuantResultArchive.Row(reading.id, reading.name, reading.response, Double.NaN, rf, reading.knownConcentration));
			}
			factorRows.add(factors);
			archived.add(new QuantResultArchive.Sheet(standard.label, rows));
		}
		Map<String, Double> averaged = averageFactors(ids, factorRows);
		Map<String, WorkingCurve> curves = new LinkedHashMap<>();
		if(mode == Mode.MULTI_POINT) {
			for(String id : ids) {
				double[] x = new double[standardList.size()];
				double[] y = new double[standardList.size()];
				for(int i = 0; i < standardList.size(); i++) {
					Reading reading = find(standardList.get(i), id);
					x[i] = reading.knownConcentration;
					y[i] = curveResponse(reading, internalStandard);
				}
				WorkingCurve curve = WorkingCurve.fit(x, y, curveOrder, throughOrigin);
				if(!curve.isValid()) {
					return fail(standardList.get(0).label, nameOf(standardList.get(0), id) + "\uff1a" + curve.getMessage(), archived);
				}
				curves.put(id, curve);
			}
		}
		List<SampleResult> quantified = new ArrayList<>();
		for(Injection sample : sampleList) {
			String mismatch = sameIds(sample, ids);
			if(mismatch != null) {
				return fail(sample.label, mismatch, archived);
			}
			String problem = injectionProblem(sample, internalStandard, false);
			if(problem != null) {
				return fail(sample.label, problem, archived);
			}
			double[] concentration = new double[ids.size()];
			if(mode == Mode.CORRECTED_NORMALIZATION) {
				double[] response = new double[ids.size()];
				double[] rf = new double[ids.size()];
				for(int i = 0; i < ids.size(); i++) {
					response[i] = find(sample, ids.get(i)).response;
					rf[i] = averaged.get(ids.get(i));
				}
				NormalizationMath.Outcome outcome = NormalizationMath.correctedNormalization(response, rf, multiplier, divisor);
				if(!outcome.ok) {
					return fail(sample.label, outcome.reason, archived);
				}
				concentration = outcome.percent;
			} else if(mode == Mode.MULTI_POINT) {
				for(int i = 0; i < ids.size(); i++) {
					Reading reading = find(sample, ids.get(i));
					double value = curves.get(ids.get(i)).concentrationOf(curveResponse(reading, internalStandard));
					value = ConcentrationScale.apply(value, multiplier, divisor);
					if(!Double.isFinite(value)) {
						return fail(sample.label, reading.name + " \u4e0d\u80fd\u7531\u5de5\u4f5c\u66f2\u7ebf\u8ba1\u7b97\u6d53\u5ea6\u3002", archived);
					}
					concentration[i] = value;
				}
			} else {
				for(int i = 0; i < ids.size(); i++) {
					Reading reading = find(sample, ids.get(i));
					double value = sampleConcentration(reading, averaged.get(ids.get(i)), internalStandard);
					value = ConcentrationScale.apply(value, multiplier, divisor);
					if(!Double.isFinite(value)) {
						return fail(sample.label, reading.name + " \u4e0d\u80fd\u6309\u5355\u70b9\u6821\u6b63\u8ba1\u7b97\u6d53\u5ea6\u3002", archived);
					}
					concentration[i] = value;
				}
			}
			quantified.add(new SampleResult(sample.label, ids, concentration));
		}
		return new Result(true, "", "", averaged, curves, archived, quantified);
	}

	private static Result fail(String label, String reason, List<QuantResultArchive.Sheet> archived) {

		return new Result(false, label, reason, Map.of(), Map.of(), archived, List.of());
	}

	private static List<String> idsOf(Injection injection) {

		List<String> ids = new ArrayList<>();
		for(Reading reading : injection.readings) {
			ids.add(reading.id);
		}
		return ids;
	}

	private static String sameIds(Injection injection, List<String> ids) {

		if(injection.readings.size() != ids.size()) {
			return "\u7ec4\u5206\u6570\u76ee\u4e0e\u6807\u51c6\u4e0d\u4e00\u81f4\u3002";
		}
		for(int i = 0; i < ids.size(); i++) {
			if(!ids.get(i).equals(injection.readings.get(i).id)) {
				return "\u7ec4\u5206\u987a\u5e8f\u4e0e\u6807\u51c6\u4e0d\u4e00\u81f4\u3002";
			}
		}
		return null;
	}

	private static String injectionProblem(Injection injection, boolean internalStandard, boolean standard) {

		for(Reading reading : injection.readings) {
			if(!reading.matched || !Double.isFinite(reading.response) || reading.response <= 0.0d) {
				return reading.name + " \u6ca1\u6709\u53ef\u7528\u7684\u5cf0\u54cd\u5e94\u3002";
			}
			if(standard && (!(reading.knownConcentration > 0.0d) || !Double.isFinite(reading.knownConcentration))) {
				return reading.name + " \u672a\u586b\u5199\u6807\u51c6\u6d53\u5ea6\u3002";
			}
			if(internalStandard && (!Double.isFinite(reading.istdResponse) || reading.istdResponse <= 0.0d || !Double.isFinite(reading.istdAmount) || reading.istdAmount <= 0.0d)) {
				return "\u5185\u6807\u54cd\u5e94\u6216\u5185\u6807\u91cf\u65e0\u6548\u3002";
			}
		}
		return null;
	}

	private static double factor(Reading reading, boolean internalStandard) {

		if(internalStandard) {
			return InternalStandardMath.responseFactor(reading.knownConcentration, reading.istdAmount, reading.istdResponse, reading.response);
		}
		return ExternalStandardMath.responseFactor(reading.knownConcentration, reading.response);
	}

	private static double sampleConcentration(Reading reading, double responseFactor, boolean internalStandard) {

		if(internalStandard) {
			return InternalStandardMath.concentrationGramsPerLiter(responseFactor, reading.istdAmount, reading.response, reading.istdResponse);
		}
		return ExternalStandardMath.concentrationGramsPerLiter(responseFactor, reading.response);
	}

	private static double curveResponse(Reading reading, boolean internalStandard) {

		if(!internalStandard) {
			return reading.response;
		}
		return (reading.response / reading.istdResponse) * reading.istdAmount;
	}

	private static Map<String, Double> averageFactors(List<String> ids, List<Map<String, Double>> rows) {

		Map<String, Double> averaged = new LinkedHashMap<>();
		for(String id : ids) {
			double sum = 0.0d;
			int count = 0;
			for(Map<String, Double> row : rows) {
				Double value = row.get(id);
				if(value != null && Double.isFinite(value)) {
					sum += value;
					count++;
				}
			}
			averaged.put(id, count == 0 ? Double.NaN : sum / count);
		}
		return averaged;
	}

	private static Reading find(Injection injection, String id) {

		for(Reading reading : injection.readings) {
			if(reading.id.equals(id)) {
				return reading;
			}
		}
		return injection.readings.get(0);
	}

	private static String nameOf(Injection injection, String id) {

		return find(injection, id).name;
	}
}
