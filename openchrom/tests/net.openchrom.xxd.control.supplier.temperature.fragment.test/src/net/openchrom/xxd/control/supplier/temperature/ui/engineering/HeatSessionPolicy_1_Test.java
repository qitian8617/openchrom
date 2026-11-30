/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.xxd.control.supplier.temperature.ui.engineering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import net.openchrom.xxd.control.supplier.temperature.ui.engineering.HeatSessionPolicy.RemoteAction;
import net.openchrom.xxd.control.supplier.temperature.ui.engineering.HeatSessionPolicy.RemoteDecision;
import net.openchrom.xxd.control.supplier.temperature.ui.engineering.HeatSessionPolicy.RemoteInput;
import net.openchrom.xxd.control.supplier.temperature.ui.engineering.HeatSessionPolicy.StatusText;
import net.openchrom.xxd.control.supplier.temperature.ui.engineering.HeatSessionPolicy.StopResult;
import net.openchrom.xxd.control.supplier.temperature.ui.engineering.HeatSessionPolicy.ZoneSample;

public class HeatSessionPolicy_1_Test {

	private static final String WRITE_FAIL = "Device rejected STOP_DETECTOR_HEAT (WRITE_FAIL)";

	@Test
	public void checkboxMaskPlusStaleHeatDoesNotReadoptCoolingZones() {

		RemoteDecision decision = HeatSessionPolicy.decide(coolingAfterStop(false));
		assertEquals(RemoteAction.IGNORE, decision.action());
		assertFalse(decision.inletHeating());
		assertFalse(decision.detectorHeating());
		assertFalse(decision.ovenRunning());
		assertFalse(decision.ovenQueued());
		assertFalse(decision.releaseJustStopped());
	}

	@Test
	public void justStoppedLatchIgnoresInFlightDuty() {

		ZoneSample inlet = ZoneSample.aux(true, 40);
		ZoneSample detector = ZoneSample.aux(true, 35);
		ZoneSample oven = ZoneSample.oven(true, 0, 0, 0);
		RemoteDecision decision = HeatSessionPolicy.decide(input(true, false, false, false, true, true, 7, inlet, detector, oven));
		assertEquals(RemoteAction.IGNORE, decision.action());
		assertFalse(decision.releaseJustStopped());
	}

	@Test
	public void justStoppedReleasesOnlyWhenHeatAndHeatersAreOff() {

		RemoteDecision decision = HeatSessionPolicy.decide(coolingAfterStop(true));
		assertEquals(RemoteAction.IGNORE, decision.action());
		assertFalse(decision.releaseJustStopped());
		ZoneSample off = ZoneSample.aux(true, 0);
		ZoneSample oven = ZoneSample.oven(true, 0, 0, 0);
		RemoteDecision idle = HeatSessionPolicy.decide(input(true, false, false, false, false, true, 7, off, off, oven));
		assertTrue(idle.releaseJustStopped());
		assertEquals(RemoteAction.IGNORE, idle.action());
	}

	@Test
	public void detectorDutyAdoptsDetectorOnlyAndKeepsSelAsCheckboxMask() {

		ZoneSample inlet = ZoneSample.aux(true, 0);
		ZoneSample detector = ZoneSample.aux(true, 40);
		ZoneSample oven = ZoneSample.oven(true, 0, 0, 0);
		RemoteDecision decision = HeatSessionPolicy.decide(input(false, false, false, false, true, true, 7, inlet, detector, oven));
		assertEquals(RemoteAction.ADOPT, decision.action());
		assertFalse(decision.inletHeating());
		assertTrue(decision.detectorHeating());
		assertTrue(decision.checkInlet());
		assertTrue(decision.checkDetector());
		assertTrue(decision.ovenQueued());
		assertFalse(decision.ovenRunning());
	}

	@Test
	public void zeroDutyNearSetpointDoesNotCountAsHeating() {

		RemoteDecision decision = HeatSessionPolicy.decide(coolingAfterStop(false));
		assertEquals(RemoteAction.IGNORE, decision.action());
	}

	@Test
	public void knownZeroDutyBeatsStaleZoneFlag() {

		assertFalse(HeatSessionPolicy.auxHeaterOn(ZoneSample.aux(true, 0, Boolean.TRUE)));
		assertTrue(HeatSessionPolicy.auxHeaterOn(ZoneSample.aux(false, 0, Boolean.TRUE)));
		assertFalse(HeatSessionPolicy.auxHeaterOn(ZoneSample.aux(false, 0, null)));
		assertTrue(HeatSessionPolicy.auxHeaterOn(ZoneSample.aux(true, 8, Boolean.FALSE)));
	}

	@Test
	public void busyPollDoesNotAdopt() {

		ZoneSample detector = ZoneSample.aux(true, 40);
		RemoteDecision decision = HeatSessionPolicy.decide(input(false, true, false, false, true, true, 2, ZoneSample.aux(true, 0), detector, ZoneSample.oven(true, 0, 0, 0)));
		assertEquals(RemoteAction.IGNORE, decision.action());
	}

	@Test
	public void localSessionStaysWhenAggregateHeatRemainsAndDutyIsZero() {

		RemoteDecision decision = HeatSessionPolicy.decide(input(false, false, true, false, true, true, 7, ZoneSample.aux(true, 0), ZoneSample.aux(true, 0), ZoneSample.oven(true, 0, 0, 0)));
		assertEquals(RemoteAction.IGNORE, decision.action());
	}

	@Test
	public void adoptedHoldWithDutyZeroStaysRunning() {

		RemoteDecision decision = HeatSessionPolicy.decide(input(false, false, true, true, true, true, 7, ZoneSample.aux(true, 0), ZoneSample.aux(true, 0), ZoneSample.oven(true, 0, 0, 0)));
		assertEquals(RemoteAction.IGNORE, decision.action());
		assertFalse(decision.releaseJustStopped());
	}

	@Test
	public void runningOvenProgramIsStillHeatingWhenDutyIsZero() {

		ZoneSample oven = ZoneSample.oven(true, 0, 2, 2);
		RemoteDecision decision = HeatSessionPolicy.decide(input(false, false, false, false, true, true, 4, ZoneSample.aux(true, 0), ZoneSample.aux(true, 0), oven));
		assertEquals(RemoteAction.ADOPT, decision.action());
		assertTrue(decision.ovenRunning());
		assertFalse(decision.ovenQueued());
	}

	@Test
	public void endedSessionShowsStoppedEvenWhenActualIsBelowSetpoint() {

		StatusText inlet = HeatSessionPolicy.auxStatus(false, 164.5f, 180f, true);
		StatusText detector = HeatSessionPolicy.auxStatus(false, 164.1f, 180f, true);
		assertEquals("停止恒温", inlet.cn());
		assertEquals("Stop", inlet.en());
		assertEquals("停止恒温", detector.cn());
	}

	@Test
	public void holdAndOvershootWithDutyZeroStayActive() {

		assertEquals("恒温状态", HeatSessionPolicy.auxStatus(true, 179.2f, 180f, true).cn());
		assertEquals("降温状态", HeatSessionPolicy.auxStatus(true, 185.0f, 180f, true).cn());
		assertEquals("升温状态", HeatSessionPolicy.auxStatus(true, 164.5f, 180f, true).cn());
		assertEquals("恒温状态", HeatSessionPolicy.ovenStatus(oven(true, true, true, true, 2, 2, true, 0, 60.2f, 60f)).cn());
		assertEquals("降温状态", HeatSessionPolicy.ovenStatus(oven(true, true, true, true, 2, 2, true, 0, 62.0f, 60f)).cn());
	}

	@Test
	public void waitAuxRequiresARunningAuxHeater() {

		assertEquals("等待前置", HeatSessionPolicy.ovenStatus(oven(true, false, true, true, 0, 0, true, 0, 50.3f, 60f)).cn());
		assertEquals("停止恒温", HeatSessionPolicy.ovenStatus(oven(true, false, true, false, 0, 0, true, 0, 50.3f, 60f)).cn());
		assertEquals("停止恒温", HeatSessionPolicy.ovenStatus(oven(false, false, true, true, 0, 0, true, 0, 50.3f, 60f)).cn());
		assertEquals("升温状态", HeatSessionPolicy.ovenStatus(oven(true, true, true, false, 1, 1, true, 20, 50.3f, 60f)).cn());
		assertEquals("传感器故障", HeatSessionPolicy.ovenStatus(new HeatSessionPolicy.OvenStatusInput(true, true, true, true, true, "sensor", true, 1, 1, true, 10, 50f, 60f)).cn());
	}

	@Test
	public void writeFailWellBelowSetpointShowsStoppedDespiteStaleHeat() {

		StopResult result = HeatSessionPolicy.assessStop(true, true, ZoneSample.auxAt(true, 0, 164.5f, 180f), ZoneSample.auxAt(true, 0, 164.1f, 180f), ZoneSample.oven(true, 0, 0, 0), true, true, false, false, true, false, WRITE_FAIL, true);
		assertTrue(result.displayStopped());
		assertTrue(result.keepLatch());
		assertFalse(result.inletHeating());
		assertFalse(result.detectorHeating());
		assertEquals(HeatSessionPolicy.UNCONFIRMED_TITLE_CN, result.titleCn());
		assertEquals(HeatSessionPolicy.UNCONFIRMED_MESSAGE_CN, result.messageCn());
		assertTrue(result.messageCn().contains("加热功率已为 0"));
		assertFalse(result.messageCn().contains("WRITE_FAIL"));
	}

	@Test
	public void writeFailAtHoldOrOvershootKeepsTheSession() {

		StopResult hold = HeatSessionPolicy.assessStop(true, true, ZoneSample.auxAt(true, 0, 179.2f, 180f), ZoneSample.auxAt(true, 0, 180.4f, 180f), ZoneSample.oven(true, 0, 0, 0), true, true, false, true, true, false, WRITE_FAIL, true);
		assertFalse(hold.displayStopped());
		assertFalse(hold.keepLatch());
		assertTrue(hold.inletHeating());
		assertTrue(hold.detectorHeating());
		assertEquals(HeatSessionPolicy.FAIL_TITLE_CN, hold.titleCn());
		assertEquals(WRITE_FAIL, hold.messageCn());
		StopResult overshoot = HeatSessionPolicy.assessStop(true, true, ZoneSample.auxAt(true, 0, 186f, 180f), ZoneSample.aux(true, 0), ZoneSample.oven(true, 0, 0, 0), true, false, false, true, false, false, WRITE_FAIL, false);
		assertFalse(overshoot.displayStopped());
		assertTrue(overshoot.inletHeating());
		assertFalse(overshoot.detectorHeating());
	}

	@Test
	public void writeFailWithDetectorDutyStillHeatingLeavesInletOff() {

		StopResult result = HeatSessionPolicy.assessStop(true, true, ZoneSample.aux(true, 0), ZoneSample.aux(true, 12), ZoneSample.oven(true, 0, 0, 0), true, true, false, false, true, false, WRITE_FAIL, true);
		assertFalse(result.displayStopped());
		assertFalse(result.keepLatch());
		assertFalse(result.inletHeating());
		assertTrue(result.detectorHeating());
		assertTrue(result.ovenQueued());
		assertEquals(HeatSessionPolicy.FAIL_TITLE_CN, result.titleCn());
		assertEquals(WRITE_FAIL, result.messageCn());
	}

	@Test
	public void cleanStopKeepsLatchWithoutADialog() {

		StopResult result = HeatSessionPolicy.assessStop(true, false, ZoneSample.auxAt(true, 0, 180f, 180f), ZoneSample.auxAt(true, 0, 180f, 180f), ZoneSample.oven(true, 0, 0, 0), true, true, false, false, false, false, null, true);
		assertTrue(result.displayStopped());
		assertTrue(result.keepLatch());
		assertFalse(result.hasNotice());
	}

	@Test
	public void staleHeatAfterSuccessfulStopStillShowsStopped() {

		StopResult result = HeatSessionPolicy.assessStop(true, true, ZoneSample.auxAt(true, 0, 179.5f, 180f), ZoneSample.auxAt(true, 0, 180f, 180f), ZoneSample.oven(true, 0, 0, 0), true, true, false, false, false, false, null, false);
		assertTrue(result.displayStopped());
		assertTrue(result.keepLatch());
		assertFalse(result.inletHeating());
		assertEquals(HeatSessionPolicy.UNCONFIRMED_MESSAGE_CN, result.messageCn());
	}

	@Test
	public void missingDutyOnWriteFailDoesNotEndAPossibleHold() {

		StopResult result = HeatSessionPolicy.assessStop(true, true, ZoneSample.aux(false, 0), ZoneSample.aux(false, 0), ZoneSample.oven(false, 0, 0, 0), true, true, false, false, true, false, WRITE_FAIL, true);
		assertFalse(result.displayStopped());
		assertFalse(result.keepLatch());
		assertFalse(result.inletHeating());
		assertTrue(result.detectorHeating());
		assertEquals(HeatSessionPolicy.FAIL_TITLE_CN, result.titleCn());
		assertEquals(WRITE_FAIL, result.messageCn());
		assertFalse(result.messageCn().contains("加热功率已为 0"));
	}

	@Test
	public void unreadStatusDoesNotClaimPowerIsZero() {

		StopResult result = HeatSessionPolicy.assessStop(false, true, null, null, null, true, true, false, false, true, false, WRITE_FAIL, true);
		assertFalse(result.displayStopped());
		assertFalse(result.keepLatch());
		assertTrue(result.detectorHeating());
		assertEquals(HeatSessionPolicy.FAIL_TITLE_CN, result.titleCn());
		assertEquals(WRITE_FAIL, result.messageCn());
	}

	@Test
	public void detectorStopRetriesWriteFailTwiceThenSucceeds() throws IOException {

		int[] calls = new int[1];
		HeatSessionPolicy.stopDetectorHeat(() -> {
			calls[0]++;
			if(calls[0] < HeatSessionPolicy.DETECTOR_STOP_ATTEMPTS) {
				throw new IOException(WRITE_FAIL);
			}
		});
		assertEquals(HeatSessionPolicy.DETECTOR_STOP_ATTEMPTS, calls[0]);
	}

	@Test
	public void detectorStopRetriesOnceWhenTheSecondAttemptSucceeds() throws IOException {

		int[] calls = new int[1];
		HeatSessionPolicy.stopDetectorHeat(() -> {
			calls[0]++;
			if(calls[0] == 1) {
				throw new IOException(WRITE_FAIL);
			}
		});
		assertEquals(2, calls[0]);
	}

	@Test
	public void detectorStopDoesNotRetryADeniedWrite() {

		int[] calls = new int[1];
		IOException error = assertThrows(IOException.class, () -> HeatSessionPolicy.stopDetectorHeat(() -> {
			calls[0]++;
			throw new IOException("Device denied STOP_DETECTOR_HEAT (DENIED: PC holds write lock)");
		}));
		assertEquals(1, calls[0]);
		assertTrue(error.getMessage().contains("DENIED"));
	}

	@Test
	public void detectorStopGivesUpAfterTwoWriteFailRetries() {

		int[] calls = new int[1];
		IOException error = assertThrows(IOException.class, () -> HeatSessionPolicy.stopDetectorHeat(() -> {
			calls[0]++;
			throw new IOException(WRITE_FAIL);
		}));
		assertEquals(3, calls[0]);
		assertEquals(WRITE_FAIL, error.getMessage());
	}

	private static RemoteInput coolingAfterStop(boolean justStopped) {

		ZoneSample off = ZoneSample.aux(true, 0);
		return input(justStopped, false, false, false, true, true, 7, off, off, ZoneSample.oven(true, 0, 0, 0));
	}

	private static RemoteInput input(boolean justStopped, boolean busy, boolean localRunning, boolean remoteAdopted, boolean deviceHeat, boolean haveSel, int selMask, ZoneSample inlet, ZoneSample detector, ZoneSample oven) {

		return new RemoteInput(justStopped, busy, localRunning, remoteAdopted, deviceHeat, haveSel, selMask, true, true, true, inlet, detector, oven);
	}

	private static HeatSessionPolicy.OvenStatusInput oven(boolean sessionRunning, boolean sessionOvenStarted, boolean sessionWantOven, boolean auxHeaterOn, int state, int mode, boolean dutyKnown, int duty, float actual, float setpoint) {

		return new HeatSessionPolicy.OvenStatusInput(sessionRunning, sessionOvenStarted, sessionWantOven, auxHeaterOn, false, "", true, state, mode, dutyKnown, duty, actual, setpoint);
	}
}
