package com.example.app.product;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL lives in resources/mapper/ProductMapper.xml. */
@Mapper
public interface ProductMapper {

  /** Products that can be bought, by name. */
  List<Product> findActive();

  Optional<Product> findActiveById(UUID id);

  /** Active products among {@code ids}; missing or inactive ones are left out. */
  List<Product> findActiveByIds(@Param("ids") Collection<UUID> ids);
}
