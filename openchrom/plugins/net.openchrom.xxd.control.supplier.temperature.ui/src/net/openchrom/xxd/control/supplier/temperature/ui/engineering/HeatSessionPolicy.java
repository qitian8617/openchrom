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

import java.io.IOException;

/**
 * Homepage heat session rules.
 * <p>
 * {@code sel} is only the zone checkbox mask (inlet=1, detector=2, oven=4).
 * Duty 0 during an active session is a hold or overshoot, not a stopped
 * heater: status stays 恒温 / 降温 / 升温 and the button stays 停止.
 * 停止恒温 is shown only after the session ends — the operator stopped it,
 * or the device heat flag is off. A just-stopped latch blocks a stale
 * {@code heat=1} from starting that session again.
 * <p>
 * After {@code STOP_DETECTOR_HEAT} returns {@code WRITE_FAIL}, duty 0 ends
 * the session only when the operator just requested stop and the zone is
 * already well below its setpoint. A hold at the setpoint stays running.
 */
public final class HeatSessionPolicy {

	/** First try plus two WRITE_FAIL retries. F407 can time out on detector stop while duty is already 0. */
	public static final int DETECTOR_STOP_ATTEMPTS = 3;
	/** |actual-setpoint| band for inlet/detector isothermal and stable status (℃). */
	public static final float AUX_STABLE_BAND_C = 3.0f;
	public static final int SEL_INLET = 1;
	public static final int SEL_DETECTOR = 2;
	public static final int SEL_OVEN = 4;

	public static final String UNCONFIRMED_TITLE_CN = "停止加热";
	public static final String UNCONFIRMED_TITLE_EN = "Stop Heat";
	public static final String UNCONFIRMED_MESSAGE_CN = "设备确认超时，加热功率已为 0，界面按已停止显示。";
	public static final String UNCONFIRMED_MESSAGE_EN = "Device confirmation timed out. Heating power is already 0. Displayed as stopped.";
	public static final String FAIL_TITLE_CN = "停止失败";
	public static final String FAIL_TITLE_EN = "Stop failed";

	private static final float OVEN_STABLE_BAND_C = 1.0f;

	private HeatSessionPolicy() {

	}

	@FunctionalInterface
	public interface IoAttempt {

		void run() throws IOException;
	}

	public enum Tone {
		GREY, ORANGE, GREEN, BLUE, RED
	}

	public enum RemoteAction {
		IGNORE, SHOW_STOPPED, ADOPT
	}

	public record StatusText(String cn, String en, Tone tone) {
	}

	/**
	 * One zone sample. {@code dutyKnown} false means the protocol omitted
	 * duty. {@code zoneHeat} is an explicit per-zone flag when the protocol
	 * has one; null when it does not.
	 */
	public record ZoneSample(boolean dutyKnown, int duty, int state, int mode, Boolean zoneHeat, float actual, float setpoint, boolean actualKnown) {

		public static ZoneSample aux(boolean dutyKnown, int duty) {

			return aux(dutyKnown, duty, null);
		}

		public static ZoneSample aux(boolean dutyKnown, int duty, Boolean zoneHeat) {

			return new ZoneSample(dutyKnown, duty, 0, 0, zoneHeat, 0f, 0f, false);
		}

		public static ZoneSample auxAt(boolean dutyKnown, int duty, float actual, float setpoint) {

			return new ZoneSample(dutyKnown, duty, 0, 0, null, actual, setpoint, true);
		}

		public static ZoneSample oven(boolean dutyKnown, int duty, int state, int mode) {

			return new ZoneSample(dutyKnown, duty, state, mode, null, 0f, 0f, false);
		}
	}

	public record RemoteInput(boolean justStopped, boolean busy, boolean localRunning, boolean remoteAdopted, boolean deviceHeat, boolean haveSel, int selMask, boolean inletMapped, boolean detectorMapped, boolean ovenMapped, ZoneSample inlet, ZoneSample detector, ZoneSample oven) {
	}

	public record RemoteDecision(RemoteAction action, boolean releaseJustStopped, boolean inletHeating, boolean detectorHeating, boolean ovenRunning, boolean ovenQueued, boolean checkInlet, boolean checkDetector, boolean checkOven) {

		public static RemoteDecision ignore(boolean releaseJustStopped) {

			return new RemoteDecision(RemoteAction.IGNORE, releaseJustStopped, false, false, false, false, false, false, false);
		}

		public static RemoteDecision showStopped(boolean releaseJustStopped) {

			return new RemoteDecision(RemoteAction.SHOW_STOPPED, releaseJustStopped, false, false, false, false, false, false, false);
		}
	}

	public record OvenStatusInput(boolean sessionRunning, boolean sessionOvenStarted, boolean sessionWantOven, boolean auxHeaterOn, boolean fault, String faultReason, boolean valid, int state, int mode, boolean dutyKnown, int duty, float actual, float setpoint) {
	}

	public record StopResult(boolean displayStopped, boolean keepLatch, boolean inletHeating, boolean detectorHeating, boolean ovenRunning, boolean ovenQueued, String titleCn, String titleEn, String messageCn, String messageEn) {

		public boolean hasNotice() {

			return messageCn() != null && !messageCn().isBlank();
		}
	}

	public static boolean isRetryableWriteFail(Exception ex) {

		String message = ex == null ? null : ex.getMessage();
		return message != null && message.contains("WRITE_FAIL");
	}

	public static void stopDetectorHeat(IoAttempt attempt) throws IOException {

		if(attempt == null) {
			throw new IOException("Missing STOP_DETECTOR_HEAT attempt");
		}
		IOException last = null;
		int attemptIndex = 1;
		while(attemptIndex <= DETECTOR_STOP_ATTEMPTS) {
			try {
				attempt.run();
				return;
			} catch(IOException ex) {
				last = ex;
				if(attemptIndex == DETECTOR_STOP_ATTEMPTS || !isRetryableWriteFail(ex)) {
					throw ex;
				}
			}
			attemptIndex++;
		}
		if(last != null) {
			throw last;
		}
		throw new IOException("STOP_DETECTOR_HEAT failed");
	}

	/**
	 * Heater output is currently powered. Duty 0 does not end a temperature
	 * session; hold and overshoot both sit at duty 0.
	 */
	public static boolean auxHeaterOn(ZoneSample sample) {

		if(sample == null) {
			return false;
		}
		if(sample.dutyKnown()) {
			return sample.duty() > 0;
		}
		return Boolean.TRUE.equals(sample.zoneHeat());
	}

	/**
	 * Oven program is still in a non-idle state, or the heater output is on.
	 * Hold keeps {@code state != 0} while duty is 0.
	 */
	public static boolean ovenActive(ZoneSample sample) {

		if(sample == null) {
			return false;
		}
		if(sample.dutyKnown() && sample.duty() > 0) {
			return true;
		}
		if(sample.state() != 0) {
			return true;
		}
		return !sample.dutyKnown() && Boolean.TRUE.equals(sample.zoneHeat());
	}

	public static RemoteDecision decide(RemoteInput input) {

		boolean inletOn = auxHeaterOn(input.inlet());
		boolean detectorOn = auxHeaterOn(input.detector());
		boolean ovenOn = ovenActive(input.oven());
		boolean confirmedIdle = !input.deviceHeat();
		if(input.busy()) {
			return RemoteDecision.ignore(false);
		}
		if(input.justStopped() && input.localRunning()) {
			return RemoteDecision.ignore(false);
		}
		if(input.justStopped()) {
			if(input.remoteAdopted()) {
				return RemoteDecision.showStopped(confirmedIdle);
			}
			return RemoteDecision.ignore(confirmedIdle);
		}
		/*
		 * An open session stays open while the aggregate heat flag is set,
		 * including PID hold at duty 0. It ends when that flag clears.
		 */
		if(input.localRunning() || input.remoteAdopted()) {
			if(!input.deviceHeat()) {
				return RemoteDecision.showStopped(false);
			}
			return RemoteDecision.ignore(false);
		}
		int sel = input.selMask();
		boolean selInlet = input.haveSel() && (sel & SEL_INLET) != 0;
		boolean selDetector = input.haveSel() && (sel & SEL_DETECTOR) != 0;
		boolean selOven = input.haveSel() && (sel & SEL_OVEN) != 0;
		boolean inletHeating = input.inletMapped() && inletOn;
		boolean detectorHeating = input.detectorMapped() && detectorOn;
		boolean ovenRunning = input.ovenMapped() && ovenOn;
		boolean auxOn = inletOn || detectorOn;
		boolean ovenQueued = input.ovenMapped() && !ovenOn && auxOn && selOven;
		boolean anyHeating = inletHeating || detectorHeating || ovenRunning || ovenQueued;
		if(anyHeating) {
			boolean checkInlet = input.inletMapped() && (input.haveSel() ? selInlet : inletOn);
			boolean checkDetector = input.detectorMapped() && (input.haveSel() ? selDetector : detectorOn);
			boolean checkOven = input.ovenMapped() && (input.haveSel() ? selOven : ovenOn);
			return new RemoteDecision(RemoteAction.ADOPT, false, inletHeating, detectorHeating, ovenRunning, ovenQueued, checkInlet, checkDetector, checkOven);
		}
		return RemoteDecision.ignore(false);
	}

	public static StatusText auxStatus(boolean sessionHeating, float actual, float setpoint, boolean actualKnown) {

		if(!sessionHeating) {
			return stopped();
		}
		if(!actualKnown) {
			return heating();
		}
		float delta = actual - setpoint;
		if(Math.abs(delta) <= AUX_STABLE_BAND_C) {
			return stable();
		}
		if(delta < 0) {
			return heating();
		}
		return cooling();
	}

	public static StatusText ovenStatus(OvenStatusInput input) {

		if(input.fault()) {
			String reason = input.faultReason();
			if("sensor".equalsIgnoreCase(reason)) {
				return new StatusText("传感器故障", "Sensor Fault", Tone.RED);
			}
			if("overtemp".equalsIgnoreCase(reason)) {
				return new StatusText("超温保护", "Overtemp", Tone.RED);
			}
			if("deadman".equalsIgnoreCase(reason)) {
				return new StatusText("通信超时保护", "Comm Timeout", Tone.RED);
			}
			return new StatusText("柱箱故障", "Oven Fault", Tone.RED);
		}
		/*
		 * state == 0 is the oven session flag off. Duty 0 while state is
		 * still running is hold, so the label follows setpoint vs actual.
		 * 等待前置 needs the aux session, not a non-zero duty sample.
		 */
		boolean programRunning = input.sessionRunning() && input.sessionOvenStarted() && input.state() != 0;
		if(!programRunning) {
			if(input.sessionRunning() && input.sessionWantOven() && !input.sessionOvenStarted() && input.auxHeaterOn()) {
				return new StatusText("等待前置", "Wait Aux", Tone.BLUE);
			}
			return stopped();
		}
		if(!input.valid()) {
			return stopped();
		}
		switch(input.mode()) {
			case 1:
				return heating();
			case 2:
				return ovenDelta(input.actual(), input.setpoint());
			case 3:
				return cooling();
			default:
				return ovenDelta(input.actual(), input.setpoint());
		}
	}

	/**
	 * After the operator's stop commands and a fresh status/temp read.
	 * A {@code WRITE_FAIL} with duty 0 keeps the session when the zone is
	 * still near or above its setpoint (hold or overshoot). The same failure
	 * ends the session when the zone is already well below the setpoint.
	 * A stop the device accepted ends the session even if {@code heat} stays 1.
	 */
	public static StopResult assessStop(boolean readOk, boolean deviceHeat, ZoneSample inlet, ZoneSample detector, ZoneSample oven, boolean stopInlet, boolean stopDetector, boolean stopOven, boolean inletFailed, boolean detectorFailed, boolean ovenFailed, String firstError, boolean wantedOven) {

		boolean commandFailed = inletFailed || detectorFailed || ovenFailed;
		if(!readOk) {
			if(!commandFailed) {
				return stoppedResult(deviceHeat);
			}
			return stillRunning(stopInlet, stopDetector, stopOven, wantedOven, firstError);
		}
		boolean inletStay = auxStaysInSession(stopInlet, inletFailed, inlet);
		boolean detectorStay = auxStaysInSession(stopDetector, detectorFailed, detector);
		boolean ovenStay = ovenStaysInSession(stopOven, oven);
		if(inletStay || detectorStay || ovenStay) {
			boolean queued = wantedOven && !ovenStay && (inletStay || detectorStay);
			if(!commandFailed) {
				return new StopResult(false, false, inletStay, detectorStay, ovenStay, queued, null, null, null, null);
			}
			String message = errorText(firstError);
			return new StopResult(false, false, inletStay, detectorStay, ovenStay, queued, FAIL_TITLE_CN, FAIL_TITLE_EN, message, message);
		}
		return stoppedResult(commandFailed || deviceHeat);
	}

	/**
	 * @return true when this aux zone must remain in the heating session
	 */
	private static boolean auxStaysInSession(boolean inSession, boolean failed, ZoneSample sample) {

		if(!inSession) {
			return false;
		}
		if(sample == null) {
			return failed;
		}
		if(sample.dutyKnown() && sample.duty() > 0) {
			return true;
		}
		if(!sample.dutyKnown() && Boolean.TRUE.equals(sample.zoneHeat())) {
			return true;
		}
		if(!failed) {
			return false;
		}
		/*
		 * Stop was rejected. Duty 0 at or above the setpoint is hold or
		 * overshoot. Well below the setpoint, after this stop request, is
		 * already cooling.
		 */
		if(sample.actualKnown() && sample.setpoint() - sample.actual() > AUX_STABLE_BAND_C) {
			return false;
		}
		return true;
	}

	private static boolean ovenStaysInSession(boolean inSession, ZoneSample sample) {

		if(!inSession) {
			return false;
		}
		if(sample == null) {
			return true;
		}
		if(sample.state() != 0) {
			return true;
		}
		if(sample.dutyKnown() && sample.duty() > 0) {
			return true;
		}
		return !sample.dutyKnown() && Boolean.TRUE.equals(sample.zoneHeat());
	}

	private static StopResult stoppedResult(boolean explainStaleHeat) {

		if(!explainStaleHeat) {
			return new StopResult(true, true, false, false, false, false, null, null, null, null);
		}
		return new StopResult(true, true, false, false, false, false, UNCONFIRMED_TITLE_CN, UNCONFIRMED_TITLE_EN, UNCONFIRMED_MESSAGE_CN, UNCONFIRMED_MESSAGE_EN);
	}

	private static StopResult stillRunning(boolean stopInlet, boolean stopDetector, boolean stopOven, boolean wantedOven, String firstError) {

		boolean queued = wantedOven && !stopOven && (stopInlet || stopDetector);
		String message = errorText(firstError);
		return new StopResult(false, false, stopInlet, stopDetector, stopOven, queued, FAIL_TITLE_CN, FAIL_TITLE_EN, message, message);
	}

	private static StatusText ovenDelta(float actual, float setpoint) {

		float delta = actual - setpoint;
		if(Math.abs(delta) <= OVEN_STABLE_BAND_C) {
			return stable();
		}
		if(delta < 0) {
			return heating();
		}
		return cooling();
	}

	private static StatusText stopped() {

		return new StatusText("停止恒温", "Stop", Tone.GREY);
	}

	private static StatusText heating() {

		return new StatusText("升温状态", "Heating", Tone.ORANGE);
	}

	private static StatusText stable() {

		return new StatusText("恒温状态", "Stable", Tone.GREEN);
	}

	private static StatusText cooling() {

		return new StatusText("降温状态", "Cooling", Tone.BLUE);
	}

	private static String errorText(String firstError) {

		if(firstError == null || firstError.isBlank()) {
			return "WRITE_FAIL";
		}
		return firstError;
	}
}
