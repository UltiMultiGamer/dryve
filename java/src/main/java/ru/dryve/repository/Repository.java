package ru.dryve.repository;

import java.util.Collection;
import java.util.Optional;

/** Обобщённый репозиторий: абстракция хранилища (память, PostgreSQL). */
public interface Repository<T, ID> {

    Optional<T> findById(ID id);

    Collection<T> findAll();

    T save(T entity);
}
