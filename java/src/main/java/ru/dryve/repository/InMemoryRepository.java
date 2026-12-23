package ru.dryve.repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Хранилище в памяти на основе хеш-таблицы: поиск по ключу O(1). */
public class InMemoryRepository<T, ID> implements Repository<T, ID> {

    private final Map<ID, T> items = new ConcurrentHashMap<>();
    private final Function<T, ID> idOf;

    public InMemoryRepository(Function<T, ID> idOf) {
        this.idOf = idOf;
    }

    @Override
    public Optional<T> findById(ID id) {
        return Optional.ofNullable(items.get(id));
    }

    @Override
    public Collection<T> findAll() {
        return List.copyOf(items.values());
    }

    @Override
    public T save(T entity) {
        items.put(idOf.apply(entity), entity);
        return entity;
    }
}
