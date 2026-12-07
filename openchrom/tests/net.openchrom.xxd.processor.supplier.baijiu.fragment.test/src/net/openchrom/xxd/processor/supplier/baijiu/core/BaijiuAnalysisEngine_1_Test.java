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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.eclipse.chemclipse.csd.model.core.IPeakModelCSD;
import org.eclipse.chemclipse.csd.model.core.IScanCSD;
import org.eclipse.chemclipse.csd.model.implementation.ChromatogramCSD;
import org.eclipse.chemclipse.csd.model.implementation.ChromatogramPeakCSD;
import org.eclipse.chemclipse.csd.model.implementation.PeakModelCSD;
import org.eclipse.chemclipse.csd.model.implementation.ScanCSD;
import org.eclipse.chemclipse.model.core.IPeakIntensityValues;
import org.eclipse.chemclipse.model.implementation.IntegrationEntry;
import org.eclipse.chemclipse.model.implementation.PeakIntensityValues;
import org.eclipse.chemclipse.model.quantitation.IQuantitationEntry;
import org.junit.jupiter.api.Test;

public class BaijiuAnalysisEngine_1_Test {

	@Test
	public void quantifySetsMethanolOverLimitFromGbModule() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		settings.getResponseFactors().put("methanol", 1.0d);
		BaijiuQuantFixtures.seedUnitResponseFactors(settings);
		ChromatogramCSD chromatogram = new ChromatogramCSD();
		addScans(chromatogram);
		chromatogram.getPeaks().add(peak(chromatogram, 2.718d, 180.0d));
		chromatogram.getPeaks().add(peak(chromatogram, 10.582d, 1600.0d));
		BaijiuSampleInfo sample = new BaijiuSampleInfo();
		sample.setSampleNo("LD-BJ-001");
		sample.setAbvPercent(52.0d);
		sample.setRawMaterial(BaijiuRawMaterial.GRAIN);
		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(chromatogram, sample, settings);
		assertTrue(result.isSuccess(), result.getMessage());
		BaijiuQuantRow methanol = row(result, "methanol");
		assertNotNull(methanol);
		assertEquals(0.180d, methanol.getConcentrationGL(), 1.0e-6d);
		assertFalse(methanol.getOverLimit());
		assertEquals("\u672a\u8d85\u9650", methanol.getOverLimitLabel());
		assertTrue(result.getGb2757Result().isPassed());
	}

	@Test
	public void quantifyFailsWithoutPeaksInChinese() {

		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(new ChromatogramCSD(), new BaijiuSampleInfo(), BaijiuMethodSettings.defaultNongxiangFid());
		assertFalse(result.isSuccess());
		assertTrue(result.getMessage().contains("\u6ca1\u6709\u5cf0") || result.getMessage().contains("\u63a8\u8350\u79ef\u5206"));
	}

	@Test
	public void quantifyBlocksWithoutMixCalibration() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		ChromatogramCSD chromatogram = sampleChromatogram(180.0d, 1600.0d);
		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(chromatogram, demoSample(), settings);
		assertFalse(result.isSuccess(), result.getMessage());
		assertTrue(result.getRows().isEmpty());
		assertTrue(result.getGb2757Result() == null);
		assertTrue(result.getMessage().contains("\u65e0\u6cd5\u5b9a\u91cf"));
		assertTrue(result.getMessage().contains("\u5c1a\u672a\u6821\u6b63"));
		assertTrue(result.getMessage().contains("\u672a\u6821\u6b63"));
		assertTrue(result.getMessage().contains("Cannot quantify"));
		BaijiuAnalysisEngine.applyToChromatogram(chromatogram, result, demoSample());
		assertTrue(chromatogram.getHeaderData(BaijiuHeaderKeys.GB2757) == null || chromatogram.getHeaderData(BaijiuHeaderKeys.GB2757).isEmpty());
	}

	@Test
	public void quantifyBlocksWhenMethanolRfIsNaN() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		settings.getResponseFactors().put("methanol", Double.NaN);
		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(sampleChromatogram(180.0d, 1600.0d), demoSample(), settings);
		assertFalse(result.isSuccess());
		assertTrue(result.getRows().isEmpty());
		assertTrue(result.getMessage().contains("RF \u65e0\u6548") || result.getMessage().contains("invalid"));
		assertTrue(result.getMessage().contains("Cannot quantify"));
	}

	@Test
	public void quantifyBlocksWhenSampleIstdAreaIsZero() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		settings.getResponseFactors().put("methanol", 1.0d);
		BaijiuQuantFixtures.seedUnitResponseFactors(settings);
		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(sampleChromatogram(180.0d, 0.0d), demoSample(), settings);
		assertFalse(result.isSuccess());
		assertTrue(result.getMessage().contains("\u5185\u6807") && (result.getMessage().contains("0") || result.getMessage().contains("\u79ef\u5206") || result.getMessage().contains("\u5339\u914d")), result.getMessage());
	}

	@Test
	public void missingMethanolPeakStaysUnjudged() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		settings.getResponseFactors().put("methanol", 1.0d);
		BaijiuQuantFixtures.seedUnitResponseFactors(settings);
		ChromatogramCSD chromatogram = sampleChromatogram(180.0d, 1600.0d);
		chromatogram.getPeaks().remove(0);
		assertMethanolUnjudged(BaijiuAnalysisEngine.quantify(chromatogram, demoSample(), settings));
	}

	@Test
	public void unintegratedMethanolPeakStaysUnjudged() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		settings.getResponseFactors().put("methanol", 1.0d);
		BaijiuQuantFixtures.seedUnitResponseFactors(settings);
		assertMethanolUnjudged(BaijiuAnalysisEngine.quantify(sampleChromatogram(0.0d, 1600.0d), demoSample(), settings));
	}

	@Test
	public void nonFiniteMethanolConcentrationStaysUnjudged() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		settings.getResponseFactors().put("methanol", 1.0d);
		BaijiuQuantFixtures.seedUnitResponseFactors(settings);
		assertMethanolUnjudged(BaijiuAnalysisEngine.quantify(sampleChromatogram(Double.POSITIVE_INFINITY, 1600.0d), demoSample(), settings));
	}

	private static void assertMethanolUnjudged(BaijiuAnalysisResult result) {

		assertTrue(result.isSuccess(), result.getMessage());
		assertFalse(result.getRows().isEmpty());
		BaijiuQuantRow methanol = row(result, "methanol");
		assertNotNull(methanol);
		assertNull(methanol.getConcentrationGL());
		assertNull(methanol.getOverLimit());
		assertNotNull(result.getGb2757Result());
		assertFalse(result.getGb2757Result().isJudged());
		assertFalse(result.getGb2757Result().isPassed());
		assertEquals(BaijiuTerms.UNJUDGED, result.getGb2757Result().getVerdictLabel());
	}

	@Test
	public void calibrateThenQuantifyAllowsSample() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		BaijiuQuantFixtures.quantifyOnly(settings, "methanol");
		ChromatogramCSD mix = sampleChromatogram(800.0d, 1000.0d);
		String calibrated = BaijiuAnalysisEngine.calibrate(mix, settings);
		assertTrue(calibrated.contains("RF"), calibrated);
		assertTrue(BaijiuCalibrationGate.allowsQuantitation(settings), calibrated);
		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(sampleChromatogram(180.0d, 1600.0d), demoSample(), settings);
		assertTrue(result.isSuccess(), result.getMessage());
		double mixGl = settings.mixGramsPerLiter(BaijiuCatalog.byId("methanol"));
		double handRf = (mixGl / settings.getMixIstdGramsPerLiter()) * (1000.0d / 800.0d);
		double hand = handRf * settings.injectedIstdGramsPerLiter() * (180.0d / 1600.0d);
		assertEquals(0.29227698237885463d, hand, 1.0e-12d);
		assertEquals(hand, row(result, "methanol").getConcentrationGL(), 1.0e-12d);
		assertEquals(0.3632d, settings.getMixIstdGramsPerLiter(), 1.0e-12d);
		assertEquals(1.6d, settings.injectedIstdGramsPerLiter(), 1.0e-12d);
		assertTrue(result.getGb2757Result().isJudged());
	}

	@Test
	public void externalStandardMatchesHandCalculation() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.blank();
		BaijiuCompound alpha = settings.addComponent("Alpha", 1.20d, 0.05d, true);
		BaijiuCompound beta = settings.addComponent("Beta", 2.40d, 0.05d, true);
		BaijiuCompound gamma = settings.addComponent("Gamma", 3.60d, 0.05d, true);
		settings.getMixGramsPerLiter().put(alpha.getId(), 2.0d);
		settings.getMixGramsPerLiter().put(beta.getId(), 1.5d);
		settings.getMixGramsPerLiter().put(gamma.getId(), 0.8d);
		assertTrue(BaijiuCalibrationGate.isExternalStandard(settings));
		String calibrated = BaijiuAnalysisEngine.calibrate(customChromatogram(400.0d, 300.0d, 200.0d), settings);
		assertTrue(calibrated.contains("\u5916\u6807"), calibrated);
		double alphaRf = 2.0d / 400.0d;
		double betaRf = 1.5d / 300.0d;
		double gammaRf = 0.8d / 200.0d;
		assertEquals(alphaRf, settings.responseFactor(alpha.getId()), 0.0d);
		assertEquals(betaRf, settings.responseFactor(beta.getId()), 0.0d);
		assertEquals(gammaRf, settings.responseFactor(gamma.getId()), 0.0d);
		ChromatogramCSD sample = customChromatogram(100.0d, 600.0d, 50.0d);
		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(sample, demoSample(), settings);
		assertTrue(result.isSuccess(), result.getMessage());
		assertEquals(BaijiuAnalysisEngine.ESTD_METHOD, result.getCalibrationMethodLabel());
		assertEquals(alphaRf * 100.0d, row(result, alpha.getId()).getConcentrationGL(), 1.0e-12d);
		assertEquals(betaRf * 600.0d, row(result, beta.getId()).getConcentrationGL(), 1.0e-12d);
		assertEquals(gammaRf * 50.0d, row(result, gamma.getId()).getConcentrationGL(), 1.0e-12d);
		assertEquals(0.5d, row(result, alpha.getId()).getConcentrationGL(), 1.0e-12d);
		assertEquals(3.0d, row(result, beta.getId()).getConcentrationGL(), 1.0e-12d);
		assertEquals(0.2d, row(result, gamma.getId()).getConcentrationGL(), 1.0e-12d);
		BaijiuAnalysisEngine.applyToChromatogram(sample, result, demoSample());
		IQuantitationEntry written = sample.getPeaks().get(0).getQuantitationEntries().get(0);
		assertEquals(BaijiuAnalysisEngine.ESTD_METHOD, written.getCalibrationMethod());
		assertEquals(0.5d, written.getConcentration(), 1.0e-12d);
	}

	@Test
	public void externalStandardAcceptsSmallAreaResponseFactor() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.blank();
		BaijiuCompound alpha = settings.addComponent("Alpha", 1.20d, 0.05d, true);
		settings.getMixGramsPerLiter().put(alpha.getId(), 0.5d);
		assertTrue(BaijiuAnalysisEngine.calibrate(customChromatogram(1_000_000.0d, 0.0d, 0.0d), settings).contains("\u5916\u6807"));
		double handRf = 0.5d / 1_000_000.0d;
		assertEquals(handRf, settings.responseFactor(alpha.getId()), 0.0d);
		assertTrue(handRf < BaijiuCalibrationGate.MIN_RF);
		assertTrue(BaijiuCalibrationGate.allowsQuantitation(settings));
		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(customChromatogram(250_000.0d, 0.0d, 0.0d), demoSample(), settings);
		assertTrue(result.isSuccess(), result.getMessage());
		assertEquals(handRf * 250_000.0d, row(result, alpha.getId()).getConcentrationGL(), 1.0e-12d);
		assertEquals(0.125d, row(result, alpha.getId()).getConcentrationGL(), 1.0e-12d);
	}

	@Test
	public void missingExternalResponseFactorBlocksQuantitation() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.blank();
		BaijiuCompound alpha = settings.addComponent("Alpha", 1.20d, 0.05d, true);
		BaijiuCompound beta = settings.addComponent("Beta", 2.40d, 0.05d, true);
		settings.getMixGramsPerLiter().put(alpha.getId(), 2.0d);
		settings.getMixGramsPerLiter().put(beta.getId(), 1.5d);
		BaijiuAnalysisEngine.calibrate(customChromatogram(400.0d, 300.0d, 0.0d), settings);
		settings.getResponseFactors().remove(beta.getId());
		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(customChromatogram(100.0d, 600.0d, 0.0d), demoSample(), settings);
		assertFalse(result.isSuccess(), result.getMessage());
		assertTrue(result.getRows().isEmpty());
		assertTrue(result.getMessage().contains("Beta"), result.getMessage());
		assertTrue(result.getMessage().contains("Cannot quantify"), result.getMessage());
	}

	@Test
	public void externalStandardIgnoresAnInternalStandardCurve() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.blank();
		BaijiuCompound alpha = settings.addComponent("Alpha", 1.20d, 0.05d, true);
		settings.getResponseFactors().put(alpha.getId(), 0.005d);
		settings.getCalibrationFits().put(alpha.getId(), BaijiuLinearFit.stored(3, 2.0d, 0.2d, 1.0d, 99.0d));
		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(customChromatogram(100.0d, 0.0d, 0.0d), demoSample(), settings);
		assertTrue(result.isSuccess(), result.getMessage());
		assertEquals(0.5d, row(result, alpha.getId()).getConcentrationGL(), 1.0e-12d);
	}

	private static ChromatogramCSD customChromatogram(double alphaArea, double betaArea, double gammaArea) {

		ChromatogramCSD chromatogram = new ChromatogramCSD();
		addScans(chromatogram);
		if(alphaArea > 0.0d) {
			chromatogram.getPeaks().add(peak(chromatogram, 1.20d, alphaArea));
		}
		if(betaArea > 0.0d) {
			chromatogram.getPeaks().add(peak(chromatogram, 2.40d, betaArea));
		}
		if(gammaArea > 0.0d) {
			chromatogram.getPeaks().add(peak(chromatogram, 3.60d, gammaArea));
		}
		return chromatogram;
	}

	private static BaijiuSampleInfo demoSample() {

		BaijiuSampleInfo sample = new BaijiuSampleInfo();
		sample.setSampleNo("LD-BJ-001");
		sample.setAbvPercent(52.0d);
		sample.setRawMaterial(BaijiuRawMaterial.GRAIN);
		return sample;
	}

	private static ChromatogramCSD sampleChromatogram(double methanolArea, double istdArea) {

		ChromatogramCSD chromatogram = new ChromatogramCSD();
		addScans(chromatogram);
		chromatogram.getPeaks().add(peak(chromatogram, 2.718d, methanolArea));
		chromatogram.getPeaks().add(peak(chromatogram, 10.582d, istdArea));
		return chromatogram;
	}

	private static BaijiuQuantRow row(BaijiuAnalysisResult result, String id) {

		for(BaijiuQuantRow row : result.getRows()) {
			if(row.getCompound().getId().equals(id)) {
				return row;
			}
		}
		return null;
	}

	private static void addScans(ChromatogramCSD chromatogram) {

		for(int i = 1; i <= 800; i++) {
			ScanCSD scan = new ScanCSD(10.0f);
			scan.setRetentionTime(i * 1000);
			chromatogram.addScan(scan);
		}
	}

	private static ChromatogramPeakCSD peak(ChromatogramCSD chromatogram, double rtMin, double area) {

		int rt = (int)Math.round(rtMin * 60000.0d);
		IScanCSD scan = new ScanCSD((float)area);
		scan.setRetentionTime(rt);
		IPeakIntensityValues intensities = new PeakIntensityValues();
		intensities.addIntensityValue(rt - 200, 10.0f);
		intensities.addIntensityValue(rt, 100.0f);
		intensities.addIntensityValue(rt + 200, 10.0f);
		IPeakModelCSD model = new PeakModelCSD(scan, intensities);
		ChromatogramPeakCSD peak = new ChromatogramPeakCSD(model, chromatogram);
		peak.setIntegratedArea(List.of(new IntegrationEntry(area)), "test");
		return peak;
	}
}
