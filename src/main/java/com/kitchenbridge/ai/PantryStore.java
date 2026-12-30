package com.kitchenbridge.ai;

import com.kitchenbridge.auth.UserAccount;
import com.kitchenbridge.common.AppException;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Entity
@Table(name = "pantry_items", uniqueConstraints = @UniqueConstraint(columnNames = {"owner_id","normalized_name"}))
class PantryItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY) @JoinColumn(name = "owner_id") UserAccount owner;
    @Column(name = "normalized_name", nullable = false, length = 160) String keyName;
    @Column(nullable = false, length = 80) String name;
    @Column(precision = 16, scale = 4) BigDecimal quantity;
    @Column(nullable = false, length = 20) String unit;
    protected PantryItem() {}
}

@Service
public class PantryStore {
    public record Input(@NotBlank @Size(max = 80) String name,
                        @DecimalMin(value="0", inclusive=false) @Digits(integer=12, fraction=4) BigDecimal quantity,
                        @Size(max = 20) String unit) {}
    public record Stock(long id, String name, BigDecimal quantity, String unit) {}
    private final EntityManager db;
    public PantryStore(EntityManager db) { this.db = db; }

    static String key(String name) {
        return Normalizer.normalize(name, Normalizer.Form.NFKC).strip().replaceAll("(?U)\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private Stock view(PantryItem p) { return new Stock(p.id, p.name, p.quantity, p.unit); }

    @Transactional(readOnly = true)
    public List<Stock> list(long owner) {
        return db.createQuery("from PantryItem p where p.owner.id = :owner order by p.id desc", PantryItem.class)
                .setParameter("owner", owner).getResultStream().map(this::view).toList();
    }

    @Transactional
    public Stock put(long owner, Input input) {
        String normalized = key(input.name());
        if (normalized.isBlank() || normalized.length() > 160) throw AppException.badRequest("error.validation");
        // Serialize the capacity check and upsert for this user's collection only.
        UserAccount account = db.find(UserAccount.class, owner, LockModeType.PESSIMISTIC_WRITE);
        if (account == null) throw AppException.notFound("error.userNotFound");
        PantryItem row = db.createQuery("from PantryItem p where p.owner.id=:owner and p.keyName=:key", PantryItem.class)
                .setParameter("owner", owner).setParameter("key", normalized).getResultStream().findFirst().orElse(null);
        if (row == null) {
            if (db.createQuery("select count(p) from PantryItem p where p.owner.id=:owner", Long.class)
                    .setParameter("owner", owner).getSingleResult() >= 80)
                throw AppException.badRequest("error.pantryLimit");
            row = new PantryItem();
            row.owner = account;
            row.keyName = normalized;
        }
        row.name = input.name().strip();
        row.quantity = input.quantity();
        row.unit = input.unit() == null ? "" : input.unit().strip();
        if (row.id == null) db.persist(row);
        return view(row);
    }

    @Transactional
    public void remove(long owner, long id) {
        if (db.createQuery("delete from PantryItem p where p.owner.id=:owner and p.id=:id")
                .setParameter("owner", owner).setParameter("id", id).executeUpdate() != 1)
            throw AppException.notFound("error.pantryMissing");
    }
}
