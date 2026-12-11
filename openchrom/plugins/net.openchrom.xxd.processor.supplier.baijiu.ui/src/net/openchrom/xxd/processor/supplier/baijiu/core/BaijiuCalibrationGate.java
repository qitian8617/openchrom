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
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Quantitation gate. Every component the method marks as quantified needs a
 * valid response factor. Catalog identity and GB 2757 do not add another
 * requirement, and a component that is not quantified does not need an RF.
 * <p>
 * With no internal standard the factor is single-point external standard
 * ({@code RF = C_std / A_std}). With an internal standard it stays the
 * existing single-point internal-standard factor. There is no
 * warn-and-continue override.
 */
public final class BaijiuCalibrationGate {

	public static final double MIN_RF = 1.0e-4d;
	public static final double MAX_RF = 1.0e4d;
	/**
	 * External-standard RF is concentration per area, so the dimensionless
	 * internal-standard window does not apply. The wide window still rejects
	 * zero, negatives, and non-finite values.
	 */
	public static final double ESTD_MIN_RF = 1.0e-15d;
	public static final double ESTD_MAX_RF = 1.0e12d;

	public static final String OPERATOR_HINT = "\u6837\u54c1\u5b9a\u91cf\u524d\uff0c\u6bcf\u4e2a\u52fe\u9009\u5b9a\u91cf\u7684\u7ec4\u5206\u90fd\u8981\u6709\u6709\u6548\u54cd\u5e94\u56e0\u5b50\u3002\u6ca1\u6709\u5185\u6807\u65f6\u6309\u5355\u70b9\u5916\u6807\uff08\u6d53\u5ea6 = RF \u00d7 \u5cf0\u9762\u79ef\uff0cRF = \u6807\u51c6\u6d53\u5ea6 / \u6807\u51c6\u5cf0\u9762\u79ef\uff09\u3002\u65b9\u6cd5\u6307\u5b9a\u4e86\u5185\u6807\u65f6\u4ecd\u6309\u5355\u70b9\u5185\u6807\u3002\u7f3a RF \u6216 RF \u65e0\u6548\u4f1a\u963b\u6b62\u5b9a\u91cf\uff0c\u4e0d\u4f1a\u5199\u51fa\u542b\u91cf\u3002";

	private BaijiuCalibrationGate() {

	}

	public static boolean isValidResponseFactor(Double rf) {

		return isValidResponseFactor(rf, MIN_RF, MAX_RF);
	}

	public static boolean isExternalStandard(BaijiuMethodSettings settings) {

		return settings != null && settings.internalStandard() == null;
	}

	/**
	 * @return whether {@code rf} is usable for this method's quantitation mode
	 */
	public static boolean isValidResponseFactor(BaijiuMethodSettings settings, Double rf) {

		if(isExternalStandard(settings)) {
			return isValidExternalResponseFactor(rf);
		}
		return isValidResponseFactor(rf);
	}

	public static boolean isValidExternalResponseFactor(Double rf) {

		return isValidResponseFactor(rf, ESTD_MIN_RF, ESTD_MAX_RF);
	}

	private static boolean isValidResponseFactor(Double rf, double min, double max) {

		return rf != null && Double.isFinite(rf) && rf >= min && rf <= max;
	}

	public static boolean allowsQuantitation(BaijiuMethodSettings settings) {

		return blockingMessage(settings) == null;
	}

	/**
	 * @return bilingual blocking message, or {@code null} when quantification may proceed
	 */
	public static String blockingMessage(BaijiuMethodSettings settings) {

		if(settings == null) {
			return missingCalibrationMessage("\u7ec4\u5206");
		}
		List<String> invalid = new ArrayList<>();
		List<String> missing = new ArrayList<>();
		int quantified = 0;
		Map<String, Double> factors = settings.getResponseFactors();
		boolean external = isExternalStandard(settings);
		for(BaijiuCompound compound : settings.components()) {
			if(compound.isInternalStandard() || !settings.isQuantified(compound)) {
				continue;
			}
			quantified++;
			Double rf = factors.get(compound.getId());
			if(rf == null) {
				missing.add(settings.displayName(compound));
				continue;
			}
			if(!isValidResponseFactor(settings, rf)) {
				invalid.add(settings.displayName(compound) + "=" + formatRf(rf));
			}
		}
		if(!invalid.isEmpty()) {
			String detail = String.join("\u3001", invalid);
			double min = external ? ESTD_MIN_RF : MIN_RF;
			double max = external ? ESTD_MAX_RF : MAX_RF;
			String range = formatRf(min) + "\u2013" + formatRf(max);
			return bilingual( //
					"\u65e0\u6cd5\u5b9a\u91cf\uff1a\u54cd\u5e94\u56e0\u5b50 RF \u65e0\u6548\uff08" + detail + "\uff09\u3002\u5141\u8bb8\u8303\u56f4 " + range + " \u4e14\u987b\u4e3a\u6709\u9650\u6b63\u6570\u3002\u8bf7\u91cd\u65b0\u7528\u6807\u51c6\u8c31\u56fe\u505a\u6821\u6b63\uff0c\u52ff\u4f7f\u7528\u65e0\u6548 RF \u8ba1\u7b97\u542b\u91cf\u3002", //
					"Cannot quantify: response factor RF is invalid (" + detail + "). Allowed range " + range + ", finite and positive. Re-run standard calibration; do not compute concentrations from invalid RF.");
		}
		if(quantified == 0) {
			return bilingual( //
					"\u65e0\u6cd5\u5b9a\u91cf\uff1a\u65b9\u6cd5\u6ca1\u6709\u52fe\u9009\u8981\u5b9a\u91cf\u7684\u7ec4\u5206\u3002", //
					"Cannot quantify: the method has no quantified components.");
		}
		if(!missing.isEmpty()) {
			return missingCalibrationMessage(String.join("\u3001", missing));
		}
		return null;
	}

	private static String missingCalibrationMessage(String names) {

		return bilingual( //
				"\u65e0\u6cd5\u5b9a\u91cf\uff1a\u4ee5\u4e0b\u5b9a\u91cf\u7ec4\u5206\u5c1a\u672a\u6821\u6b63\uff08" + names + "\uff09\u3002\u8bf7\u5148\u6253\u5f00\u6807\u51c6\u8c31\u56fe\uff0c\u586b\u5199\u6807\u51c6\u6d53\u5ea6\uff0c\u70b9\u300c\u7528\u5f53\u524d\u8c31\u56fe\u505a\u6821\u6b63\u300d\uff0c\u7136\u540e\u518d\u5b9a\u91cf\u6837\u54c1\u3002\u672a\u6821\u6b63\u65f6\u4e0d\u4f1a\u5199\u51fa\u542b\u91cf\u3002", //
				"Cannot quantify: these quantified components have no response factor (" + names + "). Open the standard chromatogram, enter the standard concentration, click \"Calibrate from current chromatogram\", then quantify the sample. Uncalibrated methods do not write concentrations.");
	}

	private static String bilingual(String chinese, String english) {

		return chinese + "\n" + english;
	}

	private static String formatRf(Double rf) {

		if(rf == null) {
			return "null";
		}
		if(Double.isNaN(rf)) {
			return "NaN";
		}
		if(rf == Double.POSITIVE_INFINITY) {
			return "+Inf";
		}
		if(rf == Double.NEGATIVE_INFINITY) {
			return "-Inf";
		}
		return String.format(Locale.US, "%.4g", rf);
	}
}
