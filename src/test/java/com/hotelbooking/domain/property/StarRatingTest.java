package com.hotelbooking.domain.property;

import com.hotelbooking.domain.common.ValidationException;
import com.hotelbooking.domain.search.MinimumStarRatingFilter;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A property's rating and the search filter's minimum share the same one-to-five scale. */
class StarRatingTest {

    @ParameterizedTest
    @ValueSource(ints = {1, 5})
    void acceptsBothEndsOfTheScale(int stars) {
        assertThatCode(() -> new StarRating(stars)).doesNotThrowAnyException();
        assertThatCode(() -> new MinimumStarRatingFilter(stars)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6})
    void rejectsRatingsOffTheScale(int stars) {
        assertThatThrownBy(() -> new StarRating(stars)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> new MinimumStarRatingFilter(stars)).isInstanceOf(ValidationException.class);
    }
}
