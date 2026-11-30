/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.xxd.control.supplier.temperature.ui.communication;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class LiveTempDuty_1_Test {

	@Test
	public void auxDutyZeroIsKnownAndDistinctFromAMissingKey() {

		GcTcpConnection.AuxLiveTemp stopped = GcTcpConnection.AuxLiveTemp.fromDeviceJson("{\"setpoint\":\"180\",\"actual\":\"164.5\",\"valid\":\"1\",\"duty\":\"0\"}");
		assertTrue(stopped.isDutyKnown());
		assertEquals(0, stopped.getDuty());
		assertEquals(164.5f, stopped.getActual(), 0.01f);
		GcTcpConnection.AuxLiveTemp omitted = GcTcpConnection.AuxLiveTemp.fromDeviceJson("{\"setpoint\":\"180\",\"actual\":\"164.5\",\"valid\":\"1\"}");
		assertFalse(omitted.isDutyKnown());
		assertEquals(0, omitted.getDuty());
	}

	@Test
	public void ovenDutyZeroIsKnownAndIdleStateStaysIdle() {

		String json = "{\"setpoint\":\"60\",\"actual\":\"50.3\",\"valid\":\"1\",\"state\":\"0\",\"stage\":\"0\",\"duty\":\"0\",\"mode\":\"0\",\"fault\":\"0\",\"faultReason\":\"\"}";
		GcTcpConnection.OvenLiveTemp oven = GcTcpConnection.OvenLiveTemp.fromDeviceJson(json);
		assertTrue(oven.isDutyKnown());
		assertEquals(0, oven.getDuty());
		assertEquals(0, oven.getState());
		assertEquals(50.3f, oven.getActual(), 0.01f);
		String withoutDuty = "{\"setpoint\":\"60\",\"actual\":\"50.3\",\"valid\":\"1\",\"state\":\"0\",\"stage\":\"0\",\"mode\":\"0\",\"fault\":\"0\",\"faultReason\":\"\"}";
		assertFalse(GcTcpConnection.OvenLiveTemp.fromDeviceJson(withoutDuty).isDutyKnown());
	}

	@Test
	public void controlStatusSelRemainsAMaskBesideAggregateHeat() {

		GcTcpConnection.ControlStatus status = GcTcpConnection.ControlStatus.fromDeviceJson("{\"owner\":\"PC\",\"acq\":\"0\",\"heat\":\"1\",\"sel\":\"7\"}");
		assertTrue(status.isHeatRunning());
		assertTrue(status.hasSel());
		assertEquals(7, status.getSelMask());
		assertTrue(status.isPcOnline());
		assertFalse(status.isAcquiring());
	}
}
