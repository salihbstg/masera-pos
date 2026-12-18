package com.maserapos.validation;

import com.maserapos.exception.InvalidSortPropertyException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

/**
 * Sayfalama isteğindeki sort alanlarını açık bir izin listesiyle sınırlar.
 * İzin listesinde olmayan alan (ör. password, ilişki yolları, yazım hatası) 400 ile reddedilir;
 * böylece hassas alanlar sıralama yoluyla dolaylı olarak sorgulanamaz.
 */
public final class AllowedSortProperties {

    private AllowedSortProperties() {
    }

    public static void require(Pageable pageable, Set<String> allowed) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                throw new InvalidSortPropertyException(order.getProperty());
            }
        }
    }
}
