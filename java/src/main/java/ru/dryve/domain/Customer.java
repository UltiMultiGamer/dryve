package ru.dryve.domain;

import java.time.LocalDate;
import java.time.Period;
import java.util.Optional;

/** Клиент сервиса (водитель). */
public class Customer {

    public enum Verification { PENDING, VERIFIED, REJECTED, BLOCKED }

    private final long id;
    private final String fullName;
    private final LocalDate birthDate;
    private final LocalDate licenseIssuedAt;
    private Verification verification;
    private double rating;
    private int unpaidFines;

    public Customer(long id, String fullName, LocalDate birthDate, LocalDate licenseIssuedAt,
                    Verification verification, double rating) {
        this.id = id;
        this.fullName = fullName;
        this.birthDate = birthDate;
        this.licenseIssuedAt = licenseIssuedAt;
        this.verification = verification;
        this.rating = rating;
    }

    public int ageOn(LocalDate date) {
        return Period.between(birthDate, date).getYears();
    }

    public Optional<Integer> drivingExperienceOn(LocalDate date) {
        return Optional.ofNullable(licenseIssuedAt).map(issued -> Period.between(issued, date).getYears());
    }

    public void verify() { verification = Verification.VERIFIED; }
    public void addUnpaidFine() { unpaidFines++; }
    public void payFine() { unpaidFines = Math.max(0, unpaidFines - 1); }
    public void setRating(double rating) { this.rating = rating; }

    public long id() { return id; }
    public String fullName() { return fullName; }
    public Verification verification() { return verification; }
    public double rating() { return rating; }
    public int unpaidFines() { return unpaidFines; }
}
