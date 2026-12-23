package com.persianrunner;

import java.util.ArrayList;

public final class GameObjectPool<T> {

    public interface Factory<T> {
        T create();
    }

    private final ArrayList<T> freeObjects;
    private final Factory<T> factory;
    private final int maxCapacity;

    public GameObjectPool(Factory<T> factory, int initialCapacity, int maxCapacity) {
        this.factory = factory;
        this.maxCapacity = maxCapacity;
        this.freeObjects = new ArrayList<T>(initialCapacity);
        for (int i = 0; i < initialCapacity; i++) {
            freeObjects.add(factory.create());
        }
    }

    public T obtain() {
        int size = freeObjects.size();
        if (size > 0) {
            return freeObjects.remove(size - 1);
        }
        return factory.create();
    }

    public void recycle(T object) {
        if (object == null) {
            return;
        }
        if (freeObjects.size() < maxCapacity) {
            freeObjects.add(object);
        }
    }

    public void clear() {
        freeObjects.clear();
    }
}
