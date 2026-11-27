package org.example.miniloanoriginationapplication.config;

import org.example.miniloanoriginationapplication.domain.BusinessException;
import org.example.miniloanoriginationapplication.domain.Policy;
import org.example.miniloanoriginationapplication.domain.Product;
import org.example.miniloanoriginationapplication.domain.ProductRule;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Product rules and lending policy. Initial values come from application.properties (loan.product.*, loan.policy.*)
 * and can be changed at runtime (console Settings / PUT /api/config/products/{product}) - "configurable by business".
 */
@Component
public class ProductRuleProvider {
    private final Map<String, ProductRule> rules = new ConcurrentHashMap<>();
    private volatile Policy policy;

    public ProductRuleProvider(Environment env) {
        rules.put("PERSONAL", load(env, "personal", "PERSONAL", "50000", "500000", 12, 60, "20000", "12", true));
        rules.put("EDUCATION", load(env, "education", "EDUCATION", "100000", "1000000", 12, 84, "15000", "10", false));
        Policy d = Policy.defaults();
        this.policy = new Policy(
                env.getProperty("loan.policy.min-age", Integer.class, d.minAge()),
                env.getProperty("loan.policy.max-age", Integer.class, d.maxAge()),
                env.getProperty("loan.policy.max-foir", BigDecimal.class, d.maxFoir()),
                env.getProperty("loan.policy.overdue-days", Integer.class, d.overdueDays()));
    }

    private static ProductRule load(Environment env, String key, String name, String minA, String maxA,
                                    int minT, int maxT, String minInc, String rate, boolean coBorrowerAllowed) {
        String p = "loan.product." + key + ".";
        return new ProductRule(name,
                env.getProperty(p + "min-amount", BigDecimal.class, new BigDecimal(minA)),
                env.getProperty(p + "max-amount", BigDecimal.class, new BigDecimal(maxA)),
                env.getProperty(p + "min-tenure", Integer.class, minT),
                env.getProperty(p + "max-tenure", Integer.class, maxT),
                env.getProperty(p + "min-income", BigDecimal.class, new BigDecimal(minInc)),
                env.getProperty(p + "annual-rate", BigDecimal.class, new BigDecimal(rate)),
                env.getProperty(p + "co-borrower-allowed", Boolean.class, coBorrowerAllowed));
    }

    public ProductRule get(String product) {
        return rules.get(Product.parse(product).name());
    }

    public List<ProductRule> all() {
        return new ArrayList<>(rules.values());
    }

    public Policy policy() {
        return policy;
    }

    public void update(ProductRule rule) {
        Product.parse(rule.product());
        if (rule.minAmount().compareTo(rule.maxAmount()) > 0 || rule.minTenure() > rule.maxTenure()) {
            throw new BusinessException("Minimum cannot exceed maximum");
        }
        rules.put(rule.product().toUpperCase(), rule);
    }

    public void updatePolicy(Policy p) {
        this.policy = p;
    }
}
