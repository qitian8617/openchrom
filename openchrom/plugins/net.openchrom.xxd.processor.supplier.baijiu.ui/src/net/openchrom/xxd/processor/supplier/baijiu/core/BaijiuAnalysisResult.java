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
import java.util.Collections;
import java.util.List;

import org.eclipse.chemclipse.model.core.IChromatogram;
import org.eclipse.chemclipse.model.core.IPeak;

public final class BaijiuAnalysisResult {

	private final boolean success;
	private final String message;
	private final List<BaijiuQuantRow> rows;
	private final List<IPeak> unmatchedPeaks;
	private final IChromatogram chromatogram;
	private final double injectedIstdGL;
	private final List<String> warnings;
	private final String calibrationMethodLabel;

	public BaijiuAnalysisResult(boolean success, String message, List<BaijiuQuantRow> rows, IChromatogram chromatogram, double injectedIstdGL, List<String> warnings) {

		this(success, message, rows, List.of(), chromatogram, injectedIstdGL, warnings);
	}

	public BaijiuAnalysisResult(boolean success, String message, List<BaijiuQuantRow> rows, List<IPeak> unmatchedPeaks, IChromatogram chromatogram, double injectedIstdGL, List<String> warnings) {

		this(success, message, rows, unmatchedPeaks, chromatogram, injectedIstdGL, warnings, "ISTD");
	}

	public BaijiuAnalysisResult(boolean success, String message, List<BaijiuQuantRow> rows, List<IPeak> unmatchedPeaks, IChromatogram chromatogram, double injectedIstdGL, List<String> warnings, String calibrationMethodLabel) {

		this.success = success;
		this.message = message == null ? "" : message;
		this.rows = rows == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(rows));
		this.unmatchedPeaks = unmatchedPeaks == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(unmatchedPeaks));
		this.chromatogram = chromatogram;
		this.injectedIstdGL = injectedIstdGL;
		this.warnings = warnings == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(warnings));
		this.calibrationMethodLabel = calibrationMethodLabel == null || calibrationMethodLabel.isBlank() ? "ISTD" : calibrationMethodLabel;
	}

	public static BaijiuAnalysisResult failure(String message) {

		return new BaijiuAnalysisResult(false, message, Collections.emptyList(), Collections.emptyList(), null, Double.NaN, Collections.emptyList());
	}

	public boolean isSuccess() {

		return success;
	}

	public String getMessage() {

		return message;
	}

	public List<BaijiuQuantRow> getRows() {

		return rows;
	}

	public List<IPeak> getUnmatchedPeaks() {

		return unmatchedPeaks;
	}

	public IChromatogram getChromatogram() {

		return chromatogram;
	}

	public double getInjectedIstdGL() {

		return injectedIstdGL;
	}

	public List<String> getWarnings() {

		return warnings;
	}

	public String getCalibrationMethodLabel() {

		return calibrationMethodLabel;
	}
}
