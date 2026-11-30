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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import org.eclipse.chemclipse.csd.model.core.IChromatogramCSD;
import org.eclipse.chemclipse.csd.model.implementation.ChromatogramCSD;
import org.eclipse.chemclipse.support.ui.activator.ContextAddon;
import org.eclipse.chemclipse.support.ui.workbench.EditorSupport;
import org.eclipse.chemclipse.ux.extension.xxd.ui.editors.ChromatogramEditorCSD;
import org.eclipse.e4.core.contexts.EclipseContextFactory;
import org.eclipse.e4.core.contexts.IEclipseContext;
import org.eclipse.e4.ui.model.application.MApplication;
import org.eclipse.e4.ui.model.application.MApplicationFactory;
import org.eclipse.e4.ui.model.application.ui.basic.MBasicFactory;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.model.application.ui.basic.MPartStack;
import org.eclipse.e4.ui.workbench.modeling.EPartService;
import org.eclipse.e4.ui.workbench.modeling.EModelService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.osgi.framework.FrameworkUtil;

public class CsdEditorCapacity_1_Test {

	private Field lastActivated;
	private Method selectEditorToClose;

	@BeforeEach
	public void setUp() throws ReflectiveOperationException {

		Class<?> type = org.eclipse.core.runtime.Platform.getBundle("net.openchrom.xxd.control.supplier.temperature.ui").loadClass("net.openchrom.xxd.control.supplier.temperature.ui.acquisition.CsdEditorCapacity");
		lastActivated = type.getDeclaredField("lastActivated");
		lastActivated.setAccessible(true);
		timestamps().clear();
		selectEditorToClose = type.getDeclaredMethod("selectEditorToClose", List.class, MPart.class, IChromatogramCSD.class);
		selectEditorToClose.setAccessible(true);
	}

	@Test
	public void oldestSavedInactiveEditorIsSelected() {

		MPart first = savedPart("first.ocb", 1);
		MPart second = savedPart("second.ocb", 2);
		MPart active = savedPart("active.ocb", 3);
		MPart other = org.eclipse.e4.ui.model.application.ui.basic.MBasicFactory.INSTANCE.createPart();
		other.setElementId("other.editor");
		other.setObject(Map.of(EditorSupport.MAP_FILE, "other.ocb"));
		timestamps().put(other, 0L);
		assertSame(first, select(List.of(first, second, active, other), active, null));
	}

	@Test
	public void dirtyActiveAndLiveEditorsAreProtected() {

		MPart dirty = savedPart("dirty.ocb", 1);
		dirty.setDirty(true);
		MPart active = savedPart("active.ocb", 2);
		IChromatogramCSD live = new ChromatogramCSD();
		live.setFile(new File("live.ocb"));
		MPart livePart = savedPart("live.ocb", 3);
		livePart.setObject(live);
		MPart eligible = savedPart("eligible.ocb", 4);
		List<MPart> parts = List.of(dirty, active, livePart, eligible);
		assertSame(eligible, select(parts, active, live));
		assertNull(select(parts.subList(0, 3), active, live));
	}

	@Test
	public void unsavedEditorIsNotClosedAutomatically() {

		MPart unsaved = org.eclipse.e4.ui.model.application.ui.basic.MBasicFactory.INSTANCE.createPart();
		unsaved.setElementId(ChromatogramEditorCSD.ID);
		unsaved.setObject(new ChromatogramCSD());
		timestamps().put(unsaved, 1L);
		MPart saved = savedPart("saved.ocb", 2);
		assertSame(saved, select(List.of(unsaved, saved), null, null));
	}

	@Test
	public void capacityCheckClosesRealPartWithoutDeletingFile(@TempDir File tempDir) throws Exception {

		File firstFile = new File(tempDir, "first.ocb");
		assertTrue(firstFile.createNewFile());
		Field singletonField = ContextAddon.class.getDeclaredField("contextAddon");
		singletonField.setAccessible(true);
		Object previous = singletonField.get(null);
		MApplication application = MApplicationFactory.INSTANCE.createApplication();
		org.eclipse.e4.ui.model.application.ui.basic.MWindow window = MBasicFactory.INSTANCE.createWindow();
		application.getChildren().add(window);
		IEclipseContext applicationContext = EclipseContextFactory.getServiceContext(FrameworkUtil.getBundle(ContextAddon.class).getBundleContext());
		EModelService modelService = createImplementation(EModelService.class, "org.eclipse.e4.ui.internal.workbench.ModelServiceImpl", new Class<?>[] {IEclipseContext.class}, applicationContext);
		EPartService partService = createImplementation(EPartService.class, "org.eclipse.e4.ui.internal.workbench.PartServiceImpl", new Class<?>[] {MApplication.class, org.eclipse.e4.ui.model.application.ui.basic.MWindow.class}, application, window);
		setField(partService, "modelService", modelService);
		Class<?> historyType = org.eclipse.core.runtime.Platform.getBundle("org.eclipse.e4.ui.workbench").loadClass("org.eclipse.e4.ui.internal.workbench.PartActivationHistory");
		java.lang.reflect.Constructor<?> historyConstructor = historyType.getDeclaredConstructor(partService.getClass(), EModelService.class);
		historyConstructor.setAccessible(true);
		setField(partService, "partActivationHistory", historyConstructor.newInstance(partService, modelService));
		ContextAddon addon = new ContextAddon();
		setField(addon, "partService", partService);
		addon.postConstruct();
		try {
			MPartStack stack = MBasicFactory.INSTANCE.createPartStack();
			window.getChildren().add(stack);
			MPart first = savedPart(firstFile.getAbsolutePath(), 1);
			for(int i = 0; i < 8; i++) {
				MPart part = i == 0 ? first : savedPart(new File(tempDir, "saved-" + i + ".ocb").getAbsolutePath(), i + 1L);
				part.getTags().add(EPartService.REMOVE_ON_HIDE_TAG);
				stack.getChildren().add(part);
			}
			MPart active = stack.getChildren().get(7) instanceof MPart part ? part : null;
			stack.setSelectedElement(active);
			assertTrue(CsdEditorCapacity.ensureCapacity(stack));
			assertEquals(7, stack.getChildren().size());
			assertFalse(stack.getChildren().contains(first));
			assertTrue(stack.getChildren().contains(active));
			assertTrue(firstFile.isFile(), "Closing a tab must never delete its chromatogram file");
		} finally {
			singletonField.set(null, previous);
			applicationContext.dispose();
		}
	}

	private MPart savedPart(String name, long timestamp) {

		MPart part = MBasicFactory.INSTANCE.createPart();
		part.setElementId(ChromatogramEditorCSD.ID);
		part.setLabel(name);
		part.setObject(Map.of(EditorSupport.MAP_FILE, name));
		timestamps().put(part, timestamp);
		return part;
	}

	private MPart select(List<MPart> parts, MPart active, IChromatogramCSD live) {

		try {
			return (MPart)selectEditorToClose.invoke(null, parts, active, live);
		} catch(ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static <T> T createImplementation(Class<T> api, String className, Class<?>[] parameterTypes, Object... arguments) throws ReflectiveOperationException {

		Object implementation = org.eclipse.core.runtime.Platform.getBundle("org.eclipse.e4.ui.workbench").loadClass(className).getConstructor(parameterTypes).newInstance(arguments);
		return api.cast(implementation);
	}

	private static void setField(Object target, String name, Object value) throws ReflectiveOperationException {

		Field field = target.getClass().getDeclaredField(name);
		field.setAccessible(true);
		field.set(target, value);
	}

	@SuppressWarnings("unchecked")
	private Map<MPart, Long> timestamps() {

		try {
			return (Map<MPart, Long>)lastActivated.get(null);
		} catch(IllegalAccessException e) {
			throw new AssertionError(e);
		}
	}
}
