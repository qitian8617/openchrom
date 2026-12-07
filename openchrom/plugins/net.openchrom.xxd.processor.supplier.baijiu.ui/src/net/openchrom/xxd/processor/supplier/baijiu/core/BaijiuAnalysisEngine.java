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
import java.util.Iterator;
import java.util.List;

import org.eclipse.chemclipse.model.core.IChromatogram;
import org.eclipse.chemclipse.model.core.IPeak;
import org.eclipse.chemclipse.model.identifier.ComparisonResult;
import org.eclipse.chemclipse.model.identifier.IIdentificationTarget;
import org.eclipse.chemclipse.model.identifier.LibraryInformation;
import org.eclipse.chemclipse.model.implementation.IdentificationTarget;
import org.eclipse.chemclipse.model.implementation.QuantitationEntry;
import org.eclipse.chemclipse.model.quantitation.CalibrationMethod;
import org.eclipse.chemclipse.model.quantitation.IQuantitationEntry;
import org.eclipse.chemclipse.model.selection.IChromatogramSelection;

public final class BaijiuAnalysisEngine {

	public static final String IDENTIFIER = "Baijiu RT";
	public static final String QUANT_GROUP = "Baijiu";
	public static final String CONCENTRATION_UNIT = "g/L";
	/**
	 * ChemClipse {@code CalibrationMethod} has no ESTD constant. Single-point
	 * external standard is stored under this label.
	 */
	public static final String ESTD_METHOD = "ESTD";

	private BaijiuAnalysisEngine() {
	}

	/**
	 * Single-point RF from the current standard chromatogram. No internal
	 * standard writes {@code RF = C_std / A_std}. A designated internal
	 * standard keeps the existing ratio. Multi-point linear fit is
	 * {@link BaijiuMultipointCalibration}.
	 */
	public static String calibrate(IChromatogram chromatogram, BaijiuMethodSettings settings) {

		if(chromatogram == null) {
			return "\u6ca1\u6709\u6253\u5f00\u7684\u8272\u8c31\u56fe\u3002";
		}
		List<? extends IPeak> peaks = chromatogram.getPeaks();
		if(peaks == null || peaks.isEmpty()) {
			return "\u5f53\u524d\u8c31\u56fe\u6ca1\u6709\u5cf0\u3002\u8bf7\u5148\u70b9\u300c\u63a8\u8350\u79ef\u5206\u300d\uff0c\u6216\u624b\u52a8\u505a\u5cf0\u68c0\u6d4b\u548c\u79ef\u5206\u3002";
		}
		PeakMatchResult matchResult = PeakMatcher.matchDetailed(peaks, settings);
		if(BaijiuCalibrationGate.isExternalStandard(settings)) {
			return calibrateExternal(settings, matchResult);
		}
		BaijiuCompound istdCompound = settings.internalStandard();
		if(istdCompound == null) {
			return "\u65b9\u6cd5\u6ca1\u6709\u5185\u6807\uff0c\u65e0\u6cd5\u6309\u5185\u6807\u6cd5\u6821\u6b63\u3002";
		}
		MatchedPeak istd = matchResult.get(istdCompound.getId());
		if(istd == null) {
			return "\u672a\u5339\u914d\u5230\u5185\u6807\u5cf0\uff08" + settings.getIstdName() + "\uff09\u3002\u8bf7\u5148\u586b\u672c\u673a\u4fdd\u7559\u65f6\u95f4\u3001\u52a0\u5bbd RT \u7a97\u53e3\uff0c\u6216\u5728\u5cf0\u5339\u914d\u9875\u624b\u52a8\u6307\u5b9a\u3002";
		}
		if(!PeakMatcher.hasIntegratedArea(istd.getPeak())) {
			return "\u5185\u6807\u5cf0\u9762\u79ef\u4e3a 0\uff0c\u8bf7\u5148\u70b9\u300c\u63a8\u8350\u79ef\u5206\u300d\u6216\u624b\u52a8\u79ef\u5206\u3002";
		}
		double cIstd = settings.getMixIstdGramsPerLiter();
		if(!(cIstd > 0.0d) || !Double.isFinite(cIstd)) {
			return "\u6df7\u6807\u5185\u6807\u6d53\u5ea6\u65e0\u6548\uff0c\u8bf7\u68c0\u67e5\u6821\u51c6\u7528\u6df7\u6807\u914d\u7f6e\u3002";
		}
		int calibrated = 0;
		List<String> missing = new ArrayList<>();
		settings.getInstrumentRtMin().put(istdCompound.getId(), istd.getRetentionTimeMin());
		for(BaijiuCompound compound : settings.components()) {
			if(compound.isInternalStandard()) {
				continue;
			}
			MatchedPeak match = matchResult.get(compound.getId());
			if(match == null) {
				missing.add(settings.displayName(compound));
				continue;
			}
			settings.getInstrumentRtMin().put(compound.getId(), match.getRetentionTimeMin());
			if(!PeakMatcher.hasIntegratedArea(match.getPeak())) {
				missing.add(settings.displayName(compound) + "(\u672a\u79ef\u5206)");
				continue;
			}
			double mix = settings.mixGramsPerLiter(compound);
			if(mix <= 0.0d) {
				continue;
			}
			double rf = InternalStandardMath.responseFactor(mix, cIstd, istd.getArea(), match.getArea());
			if(BaijiuCalibrationGate.isValidResponseFactor(rf)) {
				settings.getCalibrationFits().remove(compound.getId());
				settings.getResponseFactors().put(compound.getId(), rf);
				calibrated++;
			} else {
				missing.add(settings.displayName(compound) + "(RF\u65e0\u6548)");
			}
		}
		if(calibrated == 0) {
			return "\u6ca1\u6709\u53ef\u7528\u7684\u6df7\u6807\u5cf0\u7528\u4e8e\u8ba1\u7b97 RF\u3002";
		}
		StringBuilder message = new StringBuilder();
		message.append("\u5df2\u6309\u5f53\u524d\u8c31\u56fe\u66f4\u65b0 ").append(calibrated).append(" \u4e2a\u7ec4\u5206\u7684 RF \u4e0e\u672c\u673a RT\u3002");
		if(!missing.isEmpty()) {
			message.append(" \u672a\u6821\u6b63\uff1a").append(String.join("\u3001", missing)).append("\u3002");
		}
		if(!matchResult.getUnmatched().isEmpty()) {
			message.append(" \u5c1a\u6709 ").append(matchResult.getUnmatched().size()).append(" \u4e2a\u672a\u5339\u914d\u5cf0\uff0c\u53ef\u5728\u300c\u5cf0\u5339\u914d\u300d\u9875\u624b\u52a8\u6307\u5b9a\u3002");
		}
		return message.toString();
	}

	private static String calibrateExternal(BaijiuMethodSettings settings, PeakMatchResult matchResult) {

		int calibrated = 0;
		List<String> missing = new ArrayList<>();
		for(BaijiuCompound compound : settings.components()) {
			if(compound.isInternalStandard() || !settings.isQuantified(compound)) {
				continue;
			}
			MatchedPeak match = matchResult.get(compound.getId());
			if(match == null) {
				missing.add(settings.displayName(compound));
				continue;
			}
			settings.getInstrumentRtMin().put(compound.getId(), match.getRetentionTimeMin());
			if(!PeakMatcher.hasIntegratedArea(match.getPeak())) {
				missing.add(settings.displayName(compound) + "(\u672a\u79ef\u5206)");
				continue;
			}
			double mix = settings.mixGramsPerLiter(compound);
			if(!(mix > 0.0d) || !Double.isFinite(mix)) {
				missing.add(settings.displayName(compound) + "(\u672a\u586b\u5199\u6807\u51c6\u6d53\u5ea6)");
				continue;
			}
			double rf = ExternalStandardMath.responseFactor(mix, match.getArea());
			if(BaijiuCalibrationGate.isValidExternalResponseFactor(rf)) {
				settings.getCalibrationFits().remove(compound.getId());
				settings.getResponseFactors().put(compound.getId(), rf);
				calibrated++;
			} else {
				missing.add(settings.displayName(compound) + "(RF\u65e0\u6548)");
			}
		}
		if(calibrated == 0) {
			return "\u6ca1\u6709\u53ef\u7528\u7684\u6807\u51c6\u5cf0\u7528\u4e8e\u8ba1\u7b97\u5916\u6807 RF\u3002\u8bf7\u786e\u8ba4\u52fe\u9009\u5b9a\u91cf\u3001\u6807\u51c6\u6d53\u5ea6\u548c\u5cf0\u9762\u79ef\u3002";
		}
		StringBuilder message = new StringBuilder();
		message.append("\u5df2\u6309\u5355\u70b9\u5916\u6807\u66f4\u65b0 ").append(calibrated).append(" \u4e2a\u7ec4\u5206\u7684 RF\uff08RF = \u6807\u51c6\u6d53\u5ea6 / \u6807\u51c6\u5cf0\u9762\u79ef\uff09\u3002");
		if(!missing.isEmpty()) {
			message.append(" \u672a\u6821\u6b63\uff1a").append(String.join("\u3001", missing)).append("\u3002");
		}
		if(!matchResult.getUnmatched().isEmpty()) {
			message.append(" \u5c1a\u6709 ").append(matchResult.getUnmatched().size()).append(" \u4e2a\u672a\u5339\u914d\u5cf0\uff0c\u53ef\u5728\u300c\u5cf0\u5339\u914d\u300d\u9875\u624b\u52a8\u6307\u5b9a\u3002");
		}
		return message.toString();
	}

	public static BaijiuAnalysisResult quantify(IChromatogram chromatogram, BaijiuSampleInfo sample, BaijiuMethodSettings settings) {

		if(chromatogram == null) {
			return BaijiuAnalysisResult.failure("\u6ca1\u6709\u6253\u5f00\u7684\u8272\u8c31\u56fe\u3002\u8bf7\u5148\u5728\u5de5\u4f5c\u7ad9\u6253\u5f00\u8272\u8c31\u56fe\u3002");
		}
		List<? extends IPeak> peaks = chromatogram.getPeaks();
		if(peaks == null || peaks.isEmpty()) {
			return BaijiuAnalysisResult.failure("\u5f53\u524d\u8c31\u56fe\u6ca1\u6709\u5cf0\u3002\u8bf7\u5148\u70b9\u300c\u63a8\u8350\u79ef\u5206\u300d\uff0c\u6216\u624b\u52a8\u505a\u5cf0\u68c0\u6d4b\u548c\u79ef\u5206\u3002");
		}
		QuantitationMethod quantitationMethod = settings == null ? QuantitationMethod.SINGLE_POINT : settings.getQuantitationMethod();
		if(quantitationMethod == QuantitationMethod.NORMALIZATION) {
			return quantifyNormalization(chromatogram, peaks, settings);
		}
		if(quantitationMethod == QuantitationMethod.CORRECTED_NORMALIZATION) {
			return quantifyCorrectedNormalization(chromatogram, peaks, settings);
		}
		if(quantitationMethod == QuantitationMethod.MULTI_POINT) {
			return quantifyMultipoint(chromatogram, peaks, settings);
		}
		boolean external = BaijiuCalibrationGate.isExternalStandard(settings);
		double cIstd = external ? Double.NaN : settings.injectedIstdGramsPerLiter();
		if(!external && (!(cIstd > 0.0d) || !Double.isFinite(cIstd))) {
			return BaijiuAnalysisResult.failure("\u5185\u6807\u8fdb\u6837\u6d53\u5ea6\u65e0\u6548\uff0c\u8bf7\u68c0\u67e5\u8d2e\u5907\u6db2\u6d53\u5ea6\u548c\u52a0\u5165\u4f53\u79ef\u3002");
		}
		if(sample != null && sample.hasBlockingErrors()) {
			return BaijiuAnalysisResult.failure(String.join(" ", sample.validate()));
		}
		String calibrationBlock = BaijiuCalibrationGate.blockingMessage(settings);
		if(calibrationBlock != null) {
			return BaijiuAnalysisResult.failure(calibrationBlock);
		}
		PeakMatchResult matchResult = PeakMatcher.matchDetailed(peaks, settings);
		MatchedPeak istd = null;
		if(!external) {
			BaijiuCompound istdCompound = settings.internalStandard();
			if(istdCompound == null) {
				return BaijiuAnalysisResult.failure("\u65b9\u6cd5\u6ca1\u6709\u5185\u6807\uff0c\u65e0\u6cd5\u6309\u5185\u6807\u6cd5\u5b9a\u91cf\u3002");
			}
			istd = matchResult.get(istdCompound.getId());
			if(istd == null) {
				return BaijiuAnalysisResult.failure("\u672a\u5339\u914d\u5230\u5185\u6807\u5cf0\uff08" + settings.getIstdName() + "\uff09\u3002\u53ef\u5728\u300c\u5cf0\u5339\u914d\u300d\u9875\u624b\u52a8\u6307\u5b9a\u3002");
			}
			if(!PeakMatcher.hasIntegratedArea(istd.getPeak())) {
				return BaijiuAnalysisResult.failure("\u5185\u6807\u5cf0\u9762\u79ef\u4e3a 0\uff0c\u8bf7\u5148\u79ef\u5206\u3002");
			}
		}
		List<String> warnings = new ArrayList<>();
		if(sample != null) {
			warnings.addAll(sample.validate());
		}
		List<BaijiuQuantRow> rows = new ArrayList<>();
		for(BaijiuCompound compound : settings.components()) {
			MatchedPeak match = matchResult.get(compound.getId());
			double expected = settings.expectedRtMin(compound);
			double mix = settings.mixGramsPerLiter(compound);
			Double rf = settings.responseFactor(compound.getId());
			IPeak peak = match == null ? null : match.getPeak();
			double rt = match == null ? Double.NaN : match.getRetentionTimeMin();
			double area = match == null ? 0.0d : match.getArea();
			Double concentration = null;
			String remark;
			boolean quantify = settings.isQuantified(compound);
			if(compound.isInternalStandard()) {
				concentration = cIstd;
				remark = "\u5185\u6807";
				if(match != null && !PeakMatcher.hasIntegratedArea(match.getPeak())) {
					remark = "\u5185\u6807\uff08\u672a\u79ef\u5206\uff09";
				}
			} else if(!quantify) {
				remark = BaijiuTerms.NOT_QUANTIFIED;
			} else if(match == null) {
				remark = "\u672a\u5339\u914d";
			} else if(!PeakMatcher.hasIntegratedArea(match.getPeak())) {
				remark = "\u672a\u79ef\u5206";
			} else if(!BaijiuCalibrationGate.isValidResponseFactor(settings, rf)) {
				remark = "\u672a\u6821\u6b63";
				warnings.add(settings.displayName(compound) + "\u5c1a\u672a\u6821\u6b63");
			} else {
				double value = concentration(external, rf, area, cIstd, istd, settings.getCalibrationFits().get(compound.getId()));
				if(value >= 0.0d && Double.isFinite(value)) {
					concentration = value;
					remark = "";
				} else {
					remark = "\u5b9a\u91cf\u5931\u8d25";
				}
			}
			rows.add(new BaijiuQuantRow(compound, peak, expected, rt, area, mix, rf, concentration, remark));
		}
		if(!matchResult.getUnmatched().isEmpty()) {
			warnings.add("\u5c1a\u6709 " + matchResult.getUnmatched().size() + " \u4e2a\u672a\u5339\u914d\u5cf0");
		}
		String done = external ? "\u5b9a\u91cf\u5b8c\u6210\uff08\u5355\u70b9\u5916\u6807\uff09\u3002" : "\u5b9a\u91cf\u5b8c\u6210\u3002";
		String methodLabel = external ? ESTD_METHOD : CalibrationMethod.ISTD.label();
		return new BaijiuAnalysisResult(true, done, rows, matchResult.getUnmatched(), chromatogram, cIstd, warnings, methodLabel);
	}

	private static double concentration(boolean external, Double responseFactor, double area, double injectedIstd, MatchedPeak istd, BaijiuLinearFit fit) {

		if(responseFactor == null) {
			return Double.NaN;
		}
		double rf = responseFactor.doubleValue();
		if(external) {
			return ExternalStandardMath.concentrationGramsPerLiter(rf, area);
		}
		if(istd == null || !PeakMatcher.hasIntegratedArea(istd.getPeak())) {
			return Double.NaN;
		}
		if(fit != null && fit.isValid()) {
			return (area / istd.getArea() - fit.getIntercept()) / fit.getSlope();
		}
		return InternalStandardMath.concentrationGramsPerLiter(rf, injectedIstd, area, istd.getArea());
	}

	public static void applyToChromatogram(IChromatogram chromatogram, BaijiuAnalysisResult result, BaijiuSampleInfo sample) {

		if(chromatogram == null || result == null || !result.isSuccess()) {
			return;
		}
		sample.writeTo(chromatogram);
		for(BaijiuQuantRow row : result.getRows()) {
			IPeak peak = row.getPeak();
			if(peak == null) {
				continue;
			}
			applyTarget(peak, row.getCompound());
			removePreviousQuant(peak);
			if(row.getConcentrationGL() != null && !row.getCompound().isInternalStandard()) {
				String methodLabel = result.getCalibrationMethodLabel();
				String unit = QuantitationMethod.NORMALIZATION.label().equals(methodLabel) || QuantitationMethod.CORRECTED_NORMALIZATION.label().equals(methodLabel) ? "%" : CONCENTRATION_UNIT;
				QuantitationEntry entry = new QuantitationEntry(row.getCompound().getName(), QUANT_GROUP, row.getConcentrationGL(), unit, row.getArea());
				entry.setCalibrationMethod(methodLabel == null || methodLabel.isBlank() ? CalibrationMethod.ISTD.label() : methodLabel);
				entry.setDescription(IDENTIFIER);
				peak.addQuantitationEntry(entry);
			}
		}
		chromatogram.setDirty(true);
	}

	public static void refreshSelection(IChromatogramSelection chromatogramSelection) {

		if(chromatogramSelection != null) {
			chromatogramSelection.update(true);
		}
	}

	private static void applyTarget(IPeak peak, BaijiuCompound compound) {

		Iterator<IIdentificationTarget> iterator = peak.getTargets().iterator();
		while(iterator.hasNext()) {
			IIdentificationTarget target = iterator.next();
			if(IDENTIFIER.equals(target.getIdentifier())) {
				iterator.remove();
			}
		}
		LibraryInformation libraryInformation = new LibraryInformation();
		libraryInformation.setName(compound.getName());
		IdentificationTarget identificationTarget = new IdentificationTarget(libraryInformation, new ComparisonResult(95.0f), IDENTIFIER);
		peak.getTargets().add(identificationTarget);
	}

	private static BaijiuAnalysisResult quantifyNormalization(IChromatogram chromatogram, List<? extends IPeak> peaks, BaijiuMethodSettings settings) {

		List<BaijiuCompound> analytes = analytes(settings);
		List<BaijiuQuantRow> rows = new ArrayList<>();
		double[] response;
		if(analytes.isEmpty()) {
			response = new double[peaks.size()];
			int index = 0;
			for(IPeak peak : peaks) {
				response[index++] = responseOf(peak, settings);
			}
		} else {
			PeakMatchResult matchResult = PeakMatcher.matchDetailed(peaks, settings);
			response = responses(analytes, matchResult, settings);
		}
		NormalizationMath.Outcome outcome = NormalizationMath.normalization(response, settings.getConcentrationMultiplier(), settings.getConcentrationDivisor());
		if(!outcome.ok) {
			return BaijiuAnalysisResult.failure(outcome.reason);
		}
		if(analytes.isEmpty()) {
			int index = 0;
			for(IPeak peak : peaks) {
				double rt = PeakMatcher.retentionTimeMin(peak);
				BaijiuCompound compound = new BaijiuCompound("peak-" + index, "\u5cf0 " + String.format(java.util.Locale.US, "%.3f", rt), rt, 0.0d, false, false, false, "");
				rows.add(new BaijiuQuantRow(compound, peak, rt, rt, PeakMatcher.area(peak), 0.0d, null, outcome.percent[index], ""));
				index++;
			}
		} else {
			rows.addAll(percentRows(analytes, peaks, settings, outcome.percent));
		}
		return new BaijiuAnalysisResult(true, "\u5f52\u4e00\u5b8c\u6210\uff0c\u542b\u91cf\u4e3a\u767e\u5206\u6d53\u5ea6\u3002", rows, List.of(), chromatogram, Double.NaN, List.of(), QuantitationMethod.NORMALIZATION.label());
	}

	private static BaijiuAnalysisResult quantifyCorrectedNormalization(IChromatogram chromatogram, List<? extends IPeak> peaks, BaijiuMethodSettings settings) {

		List<BaijiuCompound> analytes = analytes(settings);
		if(analytes.isEmpty()) {
			return BaijiuAnalysisResult.failure("\u6821\u6b63\u5f52\u4e00\u9700\u8981\u7ec4\u5206\u8868\u548c\u6821\u6b63\u56e0\u5b50\u3002");
		}
		PeakMatchResult matchResult = PeakMatcher.matchDetailed(peaks, settings);
		double[] response = responses(analytes, matchResult, settings);
		double[] factors = new double[analytes.size()];
		for(int i = 0; i < analytes.size(); i++) {
			Double rf = settings.responseFactor(analytes.get(i).getId());
			factors[i] = rf == null ? Double.NaN : rf.doubleValue();
		}
		NormalizationMath.Outcome outcome = NormalizationMath.correctedNormalization(response, factors, settings.getConcentrationMultiplier(), settings.getConcentrationDivisor());
		if(!outcome.ok) {
			return BaijiuAnalysisResult.failure(outcome.reason);
		}
		return new BaijiuAnalysisResult(true, "\u6821\u6b63\u5f52\u4e00\u5b8c\u6210\uff0c\u542b\u91cf\u4e3a\u767e\u5206\u6d53\u5ea6\u3002", percentRows(analytes, peaks, settings, outcome.percent), List.of(), chromatogram, Double.NaN, List.of(), QuantitationMethod.CORRECTED_NORMALIZATION.label());
	}

	private static BaijiuAnalysisResult quantifyMultipoint(IChromatogram chromatogram, List<? extends IPeak> peaks, BaijiuMethodSettings settings) {

		List<BaijiuCompound> analytes = analytes(settings);
		if(analytes.isEmpty()) {
			return BaijiuAnalysisResult.failure("\u591a\u70b9\u6821\u6b63\u9700\u8981\u7ec4\u5206\u8868\u548c\u5de5\u4f5c\u66f2\u7ebf\u3002");
		}
		PeakMatchResult matchResult = PeakMatcher.matchDetailed(peaks, settings);
		MatchedPeak istd = internalStandardPeak(settings, matchResult);
		if(settings.internalStandard() != null && istd == null) {
			return BaijiuAnalysisResult.failure("\u672a\u5339\u914d\u5230\u5185\u6807\u5cf0\u3002");
		}
		double istdAmount = settings.internalStandard() == null ? Double.NaN : settings.injectedIstdGramsPerLiter();
		if(settings.internalStandard() != null && (!(istdAmount > 0.0d) || !Double.isFinite(istdAmount))) {
			return BaijiuAnalysisResult.failure("\u672c\u9488\u5185\u6807\u91cf\u65e0\u6548\u3002");
		}
		List<BaijiuQuantRow> rows = new ArrayList<>();
		for(BaijiuCompound compound : analytes) {
			WorkingCurve curve = settings.getWorkingCurves().get(compound.getId());
			if(curve == null || !curve.isValid()) {
				return BaijiuAnalysisResult.failure(settings.displayName(compound) + " \u6ca1\u6709\u5de5\u4f5c\u66f2\u7ebf\u3002");
			}
			MatchedPeak match = matchResult.get(compound.getId());
			double raw = match == null ? 0.0d : responseOf(match.getPeak(), settings);
			double y = raw;
			if(istd != null) {
				double istdResponse = responseOf(istd.getPeak(), settings);
				if(!(istdResponse > 0.0d)) {
					return BaijiuAnalysisResult.failure("\u5185\u6807\u54cd\u5e94\u65e0\u6548\u3002");
				}
				y = (raw / istdResponse) * istdAmount;
			}
			double concentration = ConcentrationScale.apply(curve.concentrationOf(y), settings.getConcentrationMultiplier(), settings.getConcentrationDivisor());
			if(!Double.isFinite(concentration)) {
				return BaijiuAnalysisResult.failure(settings.displayName(compound) + " \u4e0d\u80fd\u7531\u5de5\u4f5c\u66f2\u7ebf\u8ba1\u7b97\u6d53\u5ea6\u3002");
			}
			rows.add(new BaijiuQuantRow(compound, match == null ? null : match.getPeak(), settings.expectedRtMin(compound), match == null ? Double.NaN : match.getRetentionTimeMin(), match == null ? 0.0d : match.getArea(), settings.mixGramsPerLiter(compound), null, concentration, ""));
		}
		return new BaijiuAnalysisResult(true, "\u591a\u70b9\u6821\u6b63\u5b8c\u6210\u3002", rows, List.of(), chromatogram, istdAmount, List.of(), QuantitationMethod.MULTI_POINT.label());
	}

	public static JointCalculation.Injection injection(String label, IChromatogram chromatogram, BaijiuMethodSettings settings, boolean standard, double istdAmountOverride) {

		List<JointCalculation.Reading> readings = new ArrayList<>();
		List<? extends IPeak> peaks = chromatogram == null ? List.of() : chromatogram.getPeaks();
		PeakMatchResult matchResult = PeakMatcher.matchDetailed(peaks == null ? List.of() : peaks, settings);
		MatchedPeak istd = internalStandardPeak(settings, matchResult);
		boolean useIstd = settings != null && settings.internalStandard() != null;
		double istdResponse = istd == null ? Double.NaN : responseOf(istd.getPeak(), settings);
		double istdAmount = Double.isFinite(istdAmountOverride) && istdAmountOverride > 0.0d ? istdAmountOverride : standard ? settings.getMixIstdGramsPerLiter() : settings.injectedIstdGramsPerLiter();
		if(!useIstd) {
			istdResponse = Double.NaN;
			istdAmount = Double.NaN;
		}
		for(BaijiuCompound compound : analytes(settings)) {
			MatchedPeak match = matchResult.get(compound.getId());
			double response = match == null ? 0.0d : responseOf(match.getPeak(), settings);
			readings.add(new JointCalculation.Reading(compound.getId(), settings.displayName(compound), settings.mixGramsPerLiter(compound), response, istdResponse, istdAmount, match != null && response > 0.0d));
		}
		return new JointCalculation.Injection(label, readings);
	}

	private static List<BaijiuCompound> analytes(BaijiuMethodSettings settings) {

		List<BaijiuCompound> analytes = new ArrayList<>();
		if(settings == null) {
			return analytes;
		}
		for(BaijiuCompound compound : settings.components()) {
			if(!compound.isInternalStandard()) {
				analytes.add(compound);
			}
		}
		return analytes;
	}

	private static double[] responses(List<BaijiuCompound> analytes, PeakMatchResult matchResult, BaijiuMethodSettings settings) {

		double[] response = new double[analytes.size()];
		for(int i = 0; i < analytes.size(); i++) {
			MatchedPeak match = matchResult.get(analytes.get(i).getId());
			response[i] = match == null ? 0.0d : responseOf(match.getPeak(), settings);
		}
		return response;
	}

	private static List<BaijiuQuantRow> percentRows(List<BaijiuCompound> analytes, List<? extends IPeak> peaks, BaijiuMethodSettings settings, double[] percent) {

		PeakMatchResult matchResult = PeakMatcher.matchDetailed(peaks, settings);
		List<BaijiuQuantRow> rows = new ArrayList<>();
		for(int i = 0; i < analytes.size(); i++) {
			BaijiuCompound compound = analytes.get(i);
			MatchedPeak match = matchResult.get(compound.getId());
			Double rf = settings.responseFactor(compound.getId());
			rows.add(new BaijiuQuantRow(compound, match == null ? null : match.getPeak(), settings.expectedRtMin(compound), match == null ? Double.NaN : match.getRetentionTimeMin(), match == null ? 0.0d : match.getArea(), settings.mixGramsPerLiter(compound), rf, percent[i], ""));
		}
		return rows;
	}

	private static MatchedPeak internalStandardPeak(BaijiuMethodSettings settings, PeakMatchResult matchResult) {

		BaijiuCompound istd = settings.internalStandard();
		if(istd == null) {
			return null;
		}
		return matchResult.get(istd.getId());
	}

	public static double responseOf(IPeak peak, BaijiuMethodSettings settings) {

		if(settings != null && settings.isQuantifyByHeight()) {
			if(peak == null || peak.getPeakModel() == null || peak.getPeakModel().getPeakMaximum() == null) {
				return 0.0d;
			}
			double signal = peak.getPeakModel().getPeakMaximum().getTotalSignal();
			return Double.isFinite(signal) && signal > 0.0d ? signal : 0.0d;
		}
		return PeakMatcher.area(peak);
	}

	private static void removePreviousQuant(IPeak peak) {

		List<IQuantitationEntry> remove = new ArrayList<>();
		for(IQuantitationEntry entry : peak.getQuantitationEntries()) {
			if(QUANT_GROUP.equals(entry.getGroup()) || IDENTIFIER.equals(entry.getDescription())) {
				remove.add(entry);
			}
		}
		if(!remove.isEmpty()) {
			peak.removeQuantitationEntries(remove);
		}
	}
}
