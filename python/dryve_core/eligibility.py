"""Проверка допуска водителя к аренде."""

MIN_AGE = 19
MIN_EXPERIENCE_YEARS = 1
PREMIUM_MIN_AGE = 23
PREMIUM_MIN_EXPERIENCE_YEARS = 3
MIN_RATING = 3.5


def full_years(start, today):
    """Число полных лет между датами. O(1)."""
    years = today.year - start.year
    if (today.month, today.day) < (start.month, start.day):
        years -= 1
    return years


def check_driver(customer, today, car_class="economy"):
    """Проверить требования к водителю. Возвращает (допуск, список причин отказа).

    Требования ужесточаются для классов premium и sport.
    """
    reasons = []
    premium = car_class in ("premium", "sport")
    min_age = PREMIUM_MIN_AGE if premium else MIN_AGE
    min_exp = PREMIUM_MIN_EXPERIENCE_YEARS if premium else MIN_EXPERIENCE_YEARS

    if customer.get("verification") != "verified":
        reasons.append("документы не подтверждены")
    if full_years(customer["birth_date"], today) < min_age:
        reasons.append("возраст менее %d лет" % min_age)
    issued = customer.get("license_issued_at")
    if issued is None:
        reasons.append("нет водительского удостоверения")
    elif full_years(issued, today) < min_exp:
        reasons.append("стаж менее %d г." % min_exp)
    if customer.get("rating", 5) < MIN_RATING:
        reasons.append("рейтинг ниже %.1f" % MIN_RATING)
    if customer.get("unpaid_fines", 0) > 0:
        reasons.append("есть неоплаченные штрафы")
    return len(reasons) == 0, reasons
