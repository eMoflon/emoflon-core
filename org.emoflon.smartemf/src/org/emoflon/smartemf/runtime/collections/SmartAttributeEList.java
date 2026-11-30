package org.emoflon.smartemf.runtime.collections;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;

import org.eclipse.emf.common.notify.Adapter;
import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.notify.NotificationChain;
import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.util.InternalEList;
import org.emoflon.smartemf.runtime.notification.SmartEMFNotification;

/**
 * Collection used by generated SmartEMF code for multi-valued EAttributes
 * (upper bound > 1 or unbounded), e.g., <code>EString [0..*]</code>.
 *
 * In contrast to {@link SmartCollection}, which is tailored to EReferences
 * (containment, eOpposites, ...), this list only holds plain data values. It
 * is ordered and, if the attribute is unique, rejects duplicates (similar to
 * EMF's EDataTypeUniqueEList / EDataTypeEList). ADD, REMOVE, and MOVE
 * notifications are sent to the adapters of the container's resource.
 *
 * All mutating operations of {@link AbstractList} (iterators, subList, removeIf,
 * ...) are routed through {@link #add(int, Object)}, {@link #set(int, Object)},
 * and {@link #remove(int)}, so they all produce notifications.
 */
public class SmartAttributeEList<T> extends AbstractList<T> implements EList<T>, InternalEList<T> {

	protected final EObject eContainer;
	protected final EAttribute feature;
	protected final boolean unique;
	protected final List<T> elements = new ArrayList<>();

	public SmartAttributeEList(EObject eContainer, EAttribute feature) {
		this(eContainer, feature, feature.isUnique());
	}

	public SmartAttributeEList(EObject eContainer, EAttribute feature, boolean unique) {
		this.eContainer = eContainer;
		this.feature = feature;
		this.unique = unique;
	}

	public EAttribute getFeature() {
		return feature;
	}

	@Override
	public T get(int index) {
		return elements.get(index);
	}

	@Override
	public int size() {
		return elements.size();
	}

	@Override
	public boolean contains(Object o) {
		return elements.contains(o);
	}

	@Override
	public int indexOf(Object o) {
		return elements.indexOf(o);
	}

	@Override
	public boolean add(T e) {
		if (unique && elements.contains(e))
			return false;
		int index = elements.size();
		elements.add(e);
		modCount++;
		sendNotification(SmartEMFNotification.createAddNotification(eContainer, feature, e, index));
		return true;
	}

	@Override
	public void add(int index, T element) {
		if (unique && elements.contains(element))
			return;
		elements.add(index, element);
		modCount++;
		sendNotification(SmartEMFNotification.createAddNotification(eContainer, feature, element, index));
	}

	@Override
	public boolean addAll(Collection<? extends T> c) {
		return addAll(elements.size(), c);
	}

	@Override
	public boolean addAll(int index, Collection<? extends T> c) {
		List<T> added = new LinkedList<>();
		for (T t : c) {
			if (unique && (elements.contains(t) || added.contains(t)))
				continue;
			added.add(t);
		}
		if (added.isEmpty())
			return false;

		elements.addAll(index, added);
		modCount++;
		if (added.size() == 1)
			sendNotification(SmartEMFNotification.createAddNotification(eContainer, feature, added.get(0), index));
		else
			sendNotification(SmartEMFNotification.createAddManyNotification(eContainer, feature, added, index));
		return true;
	}

	@Override
	public T set(int index, T element) {
		if (unique) {
			int currentIndex = elements.indexOf(element);
			if (currentIndex >= 0 && currentIndex != index)
				throw new IllegalArgumentException("The 'no duplicates' constraint is violated");
		}
		T oldValue = elements.set(index, element);
		sendNotification(SmartEMFNotification.createSetNotification(eContainer, feature, oldValue, element, index));
		return oldValue;
	}

	@Override
	public T remove(int index) {
		T oldValue = elements.remove(index);
		modCount++;
		sendNotification(SmartEMFNotification.createRemoveNotification(eContainer, feature, oldValue, index));
		return oldValue;
	}

	@Override
	public boolean remove(Object o) {
		int index = elements.indexOf(o);
		if (index < 0)
			return false;
		remove(index);
		return true;
	}

	@Override
	public boolean removeAll(Collection<?> c) {
		List<T> removed = new LinkedList<>();
		for (Iterator<T> it = elements.iterator(); it.hasNext();) {
			T elt = it.next();
			if (c.contains(elt)) {
				removed.add(elt);
				it.remove();
			}
		}
		if (removed.isEmpty())
			return false;

		modCount++;
		if (removed.size() == 1)
			sendNotification(SmartEMFNotification.createRemoveNotification(eContainer, feature, removed.get(0), -1));
		else
			sendNotification(SmartEMFNotification.createRemoveManyNotification(eContainer, feature, removed, -1));
		return true;
	}

	@Override
	public boolean retainAll(Collection<?> c) {
		List<T> toRemove = new LinkedList<>();
		for (T elt : elements) {
			if (!c.contains(elt))
				toRemove.add(elt);
		}
		return removeAll(toRemove);
	}

	@Override
	public void clear() {
		if (elements.isEmpty())
			return;
		removeAll(new LinkedList<>(elements));
	}

	@Override
	public void move(int newPosition, T object) {
		move(newPosition, elements.indexOf(object));
	}

	@Override
	public T move(int newPosition, int oldPosition) {
		if (oldPosition < 0 || oldPosition >= elements.size())
			throw new IndexOutOfBoundsException(oldPosition);
		if (newPosition < 0 || newPosition >= elements.size())
			throw new IndexOutOfBoundsException(newPosition);

		T object = elements.remove(oldPosition);
		elements.add(newPosition, object);
		if (newPosition != oldPosition)
			sendNotification(SmartEMFNotification.createMoveNotification(eContainer, feature, object, oldPosition, newPosition));
		return object;
	}

	protected void sendNotification(Notification n) {
		if (eContainer == null)
			return;
		Resource r = eContainer.eResource();
		if (r != null) {
			for (Adapter a : r.eAdapters()) {
				a.notifyChanged(n);
			}
		}
	}

	/*
	 * InternalEList: data values have no inverses, so the "basic" methods simply
	 * operate on the plain list without notifications.
	 */

	@Override
	public T basicGet(int index) {
		return elements.get(index);
	}

	@Override
	public List<T> basicList() {
		return java.util.Collections.unmodifiableList(elements);
	}

	@Override
	public Iterator<T> basicIterator() {
		return basicList().iterator();
	}

	@Override
	public ListIterator<T> basicListIterator() {
		return basicList().listIterator();
	}

	@Override
	public ListIterator<T> basicListIterator(int index) {
		return basicList().listIterator(index);
	}

	@Override
	public Object[] basicToArray() {
		return elements.toArray();
	}

	@Override
	public <T1> T1[] basicToArray(T1[] array) {
		return elements.toArray(array);
	}

	@Override
	public int basicIndexOf(Object object) {
		return elements.indexOf(object);
	}

	@Override
	public int basicLastIndexOf(Object object) {
		return elements.lastIndexOf(object);
	}

	@Override
	public boolean basicContains(Object object) {
		return elements.contains(object);
	}

	@Override
	public boolean basicContainsAll(Collection<?> collection) {
		return elements.containsAll(collection);
	}

	@Override
	public NotificationChain basicRemove(Object object, NotificationChain notifications) {
		elements.remove(object);
		modCount++;
		return notifications;
	}

	@Override
	public NotificationChain basicAdd(T object, NotificationChain notifications) {
		if (!(unique && elements.contains(object))) {
			elements.add(object);
			modCount++;
		}
		return notifications;
	}

	@Override
	public void addUnique(T object) {
		add(object);
	}

	@Override
	public void addUnique(int index, T object) {
		add(index, object);
	}

	@Override
	public boolean addAllUnique(Collection<? extends T> collection) {
		return addAll(collection);
	}

	@Override
	public boolean addAllUnique(int index, Collection<? extends T> collection) {
		return addAll(index, collection);
	}

	@Override
	public T setUnique(int index, T object) {
		return set(index, object);
	}

	@Override
	public String toString() {
		return elements.toString();
	}
}
