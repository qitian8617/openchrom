/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.xxd.control.supplier.temperature.ui.acquisition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.eclipse.chemclipse.csd.model.core.IChromatogramCSD;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.openchrom.xxd.control.supplier.temperature.ui.communication.GcAcqPayloadCodec;
import net.openchrom.xxd.control.supplier.temperature.ui.communication.GcAcqSample;

public class AcquisitionChromatogramStore_1_Test {

	@TempDir
	Path tempDir;

	@Test
	public void directoryPropertyOverridesDefault() {

		String previous = System.getProperty(AcquisitionChromatogramStore.DIRECTORY_PROPERTY);
		try {
			System.setProperty(AcquisitionChromatogramStore.DIRECTORY_PROPERTY, tempDir.resolve("runs").toString());
			assertEquals(tempDir.resolve("runs"), AcquisitionChromatogramStore.resolveDirectory());
		} finally {
			if(previous == null) {
				System.clearProperty(AcquisitionChromatogramStore.DIRECTORY_PROPERTY);
			} else {
				System.setProperty(AcquisitionChromatogramStore.DIRECTORY_PROPERTY, previous);
			}
		}
	}

	@Test
	public void emptyChromatogramFailsWithChineseReason() {

		IChromatogramCSD chromatogram = AcquisitionChromatogramStore.createChromatogram();
		AcquisitionSaveResult result = AcquisitionChromatogramStore.save(chromatogram, tempDir);
		assertFalse(result.isSuccess());
		assertEquals(0, result.getPoints());
		assertTrue(result.getReason().contains("没有采集数据"));
	}

	@Test
	public void encodePointsWriteChromatogramAndReread() throws IOException {

		List<GcAcqSample> samples = List.of(new GcAcqSample(0, 2f), new GcAcqSample(100, 20f), new GcAcqSample(200, 15f), new GcAcqSample(350, 4f));
		List<AcquisitionPoint> points = GcAcqPayloadCodec.decodeDataBatch(GcAcqPayloadCodec.encodeDataBatch(1, samples)).samples().stream().map(sample -> new AcquisitionPoint(sample.retentionTimeMs(), sample.signal())).toList();
		IChromatogramCSD chromatogram = AcquisitionChromatogramStore.fromPoints(points);
		assertEquals(4, chromatogram.getNumberOfScans());

		AcquisitionSaveResult result = AcquisitionChromatogramStore.save(chromatogram, tempDir);
		assertTrue(result.isSuccess(), () -> "save failed: " + result.getReason());
		assertNotNull(result.getFile());
		assertTrue(result.getFile().isFile());
		assertTrue(result.getFile().length() > 0L);
		assertEquals(4, result.getPoints());

		if(result.getFormat() == AcquisitionSaveResult.Format.XY || result.getFile().getName().endsWith(ChemclipseXyCsdFiles.EXTENSION)) {
			List<AcquisitionPoint> reread = ChemclipseXyCsdFiles.read(result.getFile().toPath());
			assertEquals(4, reread.size());
			assertEquals(0, reread.get(0).retentionTimeMs());
			assertEquals(2f, reread.get(0).signal(), 0.01f);
			assertEquals(350, reread.get(3).retentionTimeMs());
		} else {
			assertTrue(result.getFile().getName().endsWith(AcquisitionChromatogramStore.OCB_EXTENSION));
			assertEquals('P', (char)Files.readAllBytes(result.getFile().toPath())[0]);
			assertEquals('K', (char)Files.readAllBytes(result.getFile().toPath())[1]);
		}
	}

	@Test
	public void failedRunCanBePreservedAsEmergencyCopy() throws IOException {

		IChromatogramCSD chromatogram = (IChromatogramCSD)java.lang.reflect.Proxy.newProxyInstance(IChromatogramCSD.class.getClassLoader(), new Class<?>[] {IChromatogramCSD.class}, (proxy, method, args) -> switch(method.getName()) {
			case "getNumberOfScans" -> 2;
			case "getDataName" -> "failed-run";
			case "getScan" -> scanProxy((Integer)args[0] == 1 ? 0 : 100, (Integer)args[0] == 1 ? 2f : 3f);
			default -> throw new UnsupportedOperationException(method.getName());
		});
		java.io.File emergency = AcquisitionChromatogramStore.saveEmergency(chromatogram, tempDir);
		assertNotNull(emergency);
		assertTrue(emergency.getName().endsWith(".acq.tsv"));
		assertEquals(2, ChemclipseXyCsdFiles.read(emergency.toPath()).size());
		assertEquals(3f, ChemclipseXyCsdFiles.read(emergency.toPath()).get(1).signal(), 0.001f);
	}

	private static org.eclipse.chemclipse.csd.model.core.IScanCSD scanProxy(int retentionTime, float signal) {

		return (org.eclipse.chemclipse.csd.model.core.IScanCSD)java.lang.reflect.Proxy.newProxyInstance(org.eclipse.chemclipse.csd.model.core.IScanCSD.class.getClassLoader(), new Class<?>[] {org.eclipse.chemclipse.csd.model.core.IScanCSD.class}, (proxy, method, args) -> switch(method.getName()) {
			case "getRetentionTime" -> retentionTime;
			case "getTotalSignal" -> signal;
			default -> throw new UnsupportedOperationException(method.getName());
		});
	}

	@Test
	public void negativeDetectorCurrentIsStoredAndTimesStayOnTheSampleClock() {

		assertEquals(-2303.196f, AcquisitionChromatogramStore.normalizeSignal(-2303.196f), 0.001f);
		assertEquals(0f, AcquisitionChromatogramStore.normalizeSignal(Float.NaN));
		List<AcquisitionPoint> points = List.of(new AcquisitionPoint(0, -10f), new AcquisitionPoint(100, -2303f), new AcquisitionPoint(200, -2290f));
		IChromatogramCSD chromatogram = AcquisitionChromatogramStore.fromPoints(points);
		assertEquals(3, chromatogram.getNumberOfScans());
		assertEquals(0, chromatogram.getScan(1).getRetentionTime());
		assertEquals(200, chromatogram.getScan(3).getRetentionTime());
		assertEquals(-2303f, chromatogram.getScan(2).getTotalSignal(), 0.01f);
		assertEquals(100, chromatogram.getScanInterval());
		assertEquals(ChromatogramSignalDisplay.UNIT, chromatogram.getIntensityUnit());
	}

	@Test
	public void sanitizeRemovesPathSeparators() {

		assertEquals("run_a_b", AcquisitionChromatogramStore.sanitizeFileName("run/a\\b"));
	}
}
