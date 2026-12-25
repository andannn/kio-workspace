package kio.shared

enum class DataSourceType {
    MOCK,
    LOCAL_DB,
    PRODUCTION,
}

val CURRENT_DATA_SOURCE: DataSourceType = DataSourceType.valueOf(KIO_DATA_SOURCE)
