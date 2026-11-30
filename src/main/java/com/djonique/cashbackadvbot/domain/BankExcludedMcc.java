package com.djonique.cashbackadvbot.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/*
 * MCC-коды, которые банк исключает из кешбэка — таблица bank_excluded_mcc.
 *
 * Пример: банк даёт кешбэк на «Все покупки», но не на снятие наличных или переводы.
 * При рекомендации такие пары отбрасываются, даже если категория подходит.
 */
@Entity
@Table(name = "bank_excluded_mcc")
@Getter
@Setter
@NoArgsConstructor
public class BankExcludedMcc {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bank_id", nullable = false)
    private Bank bank;

    @Column(name = "mcc_code", nullable = false, length = 4)
    private String mccCode;
}
