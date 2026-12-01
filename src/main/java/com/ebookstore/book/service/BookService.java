package com.ebookstore.book.service;

import com.ebookstore.book.dto.request.BookRequestDto;
import com.ebookstore.book.dto.request.CreateBookRequestDto;
import com.ebookstore.book.dto.response.BookResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface BookService {

    Page<BookResponseDto> getAllBooks(Pageable pageable);

    BookResponseDto getBookById(Long id);

    Page<BookResponseDto> searchBooks(String keyword, Pageable pageable);

    BookResponseDto createBook(CreateBookRequestDto request);

    BookResponseDto updateBook(Long id, BookRequestDto request);
    
    void deactivateBook(Long id);
}