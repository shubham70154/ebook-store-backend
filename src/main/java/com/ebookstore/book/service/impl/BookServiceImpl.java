package com.ebookstore.book.service.impl;

import com.ebookstore.book.dto.request.BookRequestDto;
import com.ebookstore.book.dto.request.CreateBookRequestDto;
import com.ebookstore.book.dto.response.BookResponseDto;
import com.ebookstore.book.entity.Book;
import com.ebookstore.book.mapper.BookMapper;
import com.ebookstore.book.repository.BookRepository;
import com.ebookstore.book.service.BookService;
import com.ebookstore.exception.BookNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookServiceImpl implements BookService {

    private final BookRepository bookRepository;
    private final BookMapper bookMapper;

    @Override
    @Transactional(readOnly = true)
    public Page<BookResponseDto> getAllBooks(Pageable pageable) {
        return bookRepository.findByActiveTrue(pageable)
                .map(bookMapper::toResponseDto);
    }

    @Override
    @Transactional(readOnly = true)
    public BookResponseDto getBookById(Long id) {
        Book book = bookRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() ->
                        new BookNotFoundException(
                                String.format("Book not found with id: %s", id)
                        )
                );
        return bookMapper.toResponseDto(book);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BookResponseDto> searchBooks(String keyword, Pageable pageable) {
        if (keyword == null || keyword.isBlank()) {
            return getAllBooks(pageable);
        }
        return bookRepository.searchActiveBooks(keyword.trim(), pageable)
                .map(bookMapper::toResponseDto);
    }

    @Override
    @Transactional
    public BookResponseDto createBook(CreateBookRequestDto request) {
        Book book = Book.create(
                request.getTitle(), request.getAuthor(), request.getDescription(),
                request.getPrice(), request.getTotalQuantity(),
                request.getCategory(), request.getCoverImageUrl()
        );
        Book savedBook = bookRepository.save(book);
        log.info("Created book id={} title={}", savedBook.getId(), savedBook.getTitle());
        return bookMapper.toResponseDto(savedBook);
    }

    @Override
    @Transactional
    public BookResponseDto updateBook(Long id, BookRequestDto request) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() ->
                        new BookNotFoundException(
                                String.format("Book not found with id: %s", id)
                        )
                );
        book.updateDetails(
                request.getTitle().trim(), request.getAuthor().trim(),
                request.getDescription(), request.getPrice(),
                request.getCategory().trim(), request.getCoverImageUrl()
        );
        log.info("Updated book id={} title={}", book.getId(), book.getTitle());
        return bookMapper.toResponseDto(book);
    }

    @Override
    @Transactional
    public void deactivateBook(Long id) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() ->
                        new BookNotFoundException(
                                String.format("Book not found with id: %s", id)
                        )
                );
        book.deactivate();
        log.info("Deactivated book id={}", book.getId());
    }
}