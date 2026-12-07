package pl.groupbuy.campaign.web;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * Rules between fields of {@link CampaignRequest} (invariants of diagram 03a and the deadline in
 * the future). Each broken rule is reported on the field to correct, e.g.
 * {@code priceTiers[1].unitPrice}.
 */
@Documented
@Constraint(validatedBy = CampaignRequestValidator.class)
@Target(TYPE)
@Retention(RUNTIME)
public @interface ValidCampaignRequest {

    String message() default "kampania zawiera niespójne dane";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
