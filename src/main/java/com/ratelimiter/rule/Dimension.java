package com.ratelimiter.rule;

import java.util.Objects;

/**
 * Represents a single dimension for rate limiting configuration.
 * A dimension defines what aspect of a request is used to identify the rate limit key.
 */
public class Dimension {

    private DimensionType type;
    private String pattern;
    private String headerName;
    private String paramName;
    private String group;

    /**
     * Default constructor.
     */
    public Dimension() {
    }

    /**
     * Constructor with dimension type.
     *
     * @param type the dimension type
     */
    public Dimension(DimensionType type) {
        this.type = type;
    }

    public DimensionType getType() {
        return type;
    }

    public void setType(DimensionType type) {
        this.type = type;
    }

    public String getPattern() {
        return pattern;
    }

    public void setPattern(String pattern) {
        this.pattern = pattern;
    }

    public String getHeaderName() {
        return headerName;
    }

    public void setHeaderName(String headerName) {
        this.headerName = headerName;
    }

    public String getParamName() {
        return paramName;
    }

    public void setParamName(String paramName) {
        this.paramName = paramName;
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        this.group = group;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Dimension dimension = (Dimension) o;
        return type == dimension.type &&
                Objects.equals(pattern, dimension.pattern) &&
                Objects.equals(headerName, dimension.headerName) &&
                Objects.equals(paramName, dimension.paramName) &&
                Objects.equals(group, dimension.group);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, pattern, headerName, paramName, group);
    }

    @Override
    public String toString() {
        return "Dimension{" +
                "type=" + type +
                ", pattern='" + pattern + '\'' +
                ", headerName='" + headerName + '\'' +
                ", paramName='" + paramName + '\'' +
                ", group='" + group + '\'' +
                '}';
    }
}
