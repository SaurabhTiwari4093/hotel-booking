package com.hotelbooking.infrastructure.persistence;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Shared storage for the in-memory repositories. It keeps object references, so a loaded entity is the
 * stored one; services still call {@code save} after every change, which keeps them correct against a
 * database-backed repository that returns copies.
 */
abstract class InMemoryRepository<ID, T> {

    private final Map<ID, T> entitiesById = new ConcurrentHashMap<>();
    private final Function<T, ID> idOf;

    protected InMemoryRepository(Function<T, ID> idOf) {
        this.idOf = idOf;
    }

    public T save(T entity) {
        entitiesById.put(idOf.apply(entity), entity);
        return entity;
    }

    public Optional<T> findById(ID id) {
        return Optional.ofNullable(entitiesById.get(id));
    }

    protected Stream<T> all() {
        return entitiesById.values().stream();
    }
}
