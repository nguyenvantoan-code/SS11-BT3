package com.re.hackathong.ss11bt12;

import java.util.Optional;

public interface ProductRepository {
    Optional<Product> findById(Long id);
}

