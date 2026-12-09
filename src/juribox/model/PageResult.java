package juribox.model;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Generic paginated result container demonstrating type-safe generics and bounded wildcards.
 */
public class PageResult<T> {
    private final List<T> items;
    private final int pageNumber;
    private final int pageSize;
    private final long totalItems;
    private final int totalPages;

    public PageResult(List<T> items, int pageNumber, int pageSize, long totalItems) {
        this.items = Collections.unmodifiableList(items);
        this.pageSize = Math.max(1, pageSize);
        this.totalItems = Math.max(0, totalItems);
        this.totalPages = Math.max(1, (int) Math.ceil((double) this.totalItems / this.pageSize));
        this.pageNumber = Math.max(1, Math.min(pageNumber, this.totalPages));
    }

    public List<T> getItems() {
        return items;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public int getPageSize() {
        return pageSize;
    }

    public long getTotalItems() {
        return totalItems;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public boolean hasNext() {
        return pageNumber < totalPages;
    }

    public boolean hasPrevious() {
        return pageNumber > 1;
    }

    /**
     * Paginates an ordered list using Stream skip() and limit().
     */
    public static <E> PageResult<E> fromList(List<E> source, int requestedPage, int pageSize) {
        int safeSize = Math.max(1, pageSize);
        long total = source.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) total / safeSize));
        int safePage = Math.max(1, Math.min(requestedPage, totalPages));
        long offset = (long) (safePage - 1) * safeSize;

        List<E> slice = source.stream()
                .skip(offset)
                .limit(safeSize)
                .collect(Collectors.toList());
        return new PageResult<>(slice, safePage, safeSize, total);
    }

    /**
     * Computes average urgency score using an upper-bounded wildcard (? extends Case).
     */
    public static double averageUrgencyScore(List<? extends Case> cases) {
        return cases.stream()
                .mapToDouble(Case::calculateUrgencyScore)
                .average()
                .orElse(0.0);
    }
}
